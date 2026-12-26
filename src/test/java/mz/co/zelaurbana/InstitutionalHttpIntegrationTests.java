package mz.co.zelaurbana;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import mz.co.zelaurbana.entity.Category;
import mz.co.zelaurbana.entity.Occurrence;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class InstitutionalHttpIntegrationTests extends InstitutionalIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void unauthenticatedRequestIsRejectedWithLocalizedJson() throws Exception {
        mockMvc.perform(get("/occurrences"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.msg").value("Autenticação necessária"));
    }

    @Test
    void adminCanCreateReadAndUpdateStatusThroughHttpApi() throws Exception {
        Category category = createCategory("HTTP Iluminação");
        String token = login("admin@zelaurbana.mz", "Admin@12345");

        mockMvc.perform(post("/occurrences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Poste apagado",
                                  "description": "Poste sem iluminação na rua principal",
                                  "categoryId": %d,
                                  "latitude": %s,
                                  "longitude": %s
                                }
                                """.formatted(category.getCategoryId(),
                                geo.maioLatitude(), geo.maioLongitude())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Poste apagado"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.neighborhoodId").value(geo.maioNeighborhoodId()))
                .andExpect(jsonPath("$.responsibleEntityId").doesNotExist());

        MvcResult list = mockMvc.perform(get("/occurrences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].occurrenceId").exists())
                .andReturn();
        String occurrenceId = objectMapper.readTree(list.getResponse().getContentAsString())
                .get(0).get("occurrenceId").asString();

        mockMvc.perform(get("/occurrences/{id}", occurrenceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.occurrenceId").value(occurrenceId))
                .andExpect(jsonPath("$.categoryName").value("HTTP Iluminação"));

        mockMvc.perform(put("/occurrences/{id}", occurrenceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(get("/occurrences/{id}/history", occurrenceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].newStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[0].changedById").value(adminId));

        mockMvc.perform(get("/occurrences/{id}/assignments", occurrenceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/permissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12));
    }

    @Test
    void citizenRegistrationAndForbiddenAdminActionsUseExpectedContract() throws Exception {
        MvcResult registration = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Cidadão",
                                  "lastname": "HTTP",
                                  "email": "cidadao.http@teste.mz",
                                  "contact": "840000000",
                                  "password": "Password1"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("CIDADAO"))
                .andExpect(jsonPath("$.token").exists())
                .andReturn();
        String token = objectMapper.readTree(registration.getResponse().getContentAsString())
                .get("token").asString();

        mockMvc.perform(get("/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.msg").value("Permissão insuficiente para consultar utilizadores"));

        mockMvc.perform(post("/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Categoria Indevida\",\"description\":\"Teste\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void entityHeadCreatesStructureOverHttpAndCannotCreateGlobalRole() throws Exception {
        Category category = createCategory("HTTP Estrutura");
        EntitySetup entity = createEntity("Entidade HTTP", category.getCategoryId(),
                districtScope(geo.districtId()));
        String headEmail = userRepository.findById(entity.headUserId()).orElseThrow().getEmail();
        String token = login(headEmail, "Password1");

        mockMvc.perform(post("/responsible-entities/{id}/derivations", entity.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Derivação HTTP\",\"description\":\"Teste\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Derivação HTTP"))
                .andExpect(jsonPath("$.responsibleEntityId").value(entity.id()));

        mockMvc.perform(post("/roles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"GLOBAL_HTTP\",\"description\":\"Teste\",\"permissionIds\":[]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mockMvc.perform(post("/responsible-entities/{id}/roles", entity.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Resposta HTTP","description":"Teste",
                                 "permissionIds":[%d]}
                                """.formatted(permissionIds("RESPOND_ASSIGNED_OCCURRENCE").get(0))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.entityId").value(entity.id()))
                .andExpect(jsonPath("$.systemRole").value(false));
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("token").asString();
    }
}
