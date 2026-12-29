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

        MvcResult created = mockMvc.perform(post("/occurrences")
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
                .andExpect(jsonPath("$.responsibleEntityId").doesNotExist())
                .andReturn();
        String occurrenceId = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("occurrenceId").asString();

        mockMvc.perform(get("/occurrences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.occurrenceId == '%s')]".formatted(occurrenceId)).exists());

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
                        .content("""
                                {"name":"Derivação HTTP","description":"Teste",
                                 "contact":"840000000","active":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Derivação HTTP"))
                .andExpect(jsonPath("$.contact").value("840000000"))
                .andExpect(jsonPath("$.active").value(true))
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

    @Test
    void scopeBatchEndpointsReturnConflictsAtomically() throws Exception {
        Category category = createCategory("HTTP Lote");
        EntitySetup entity = createEntity("Entidade HTTP Lote", category.getCategoryId(),
                districtScope(geo.districtId()));
        String token = login("admin@zelaurbana.mz", "Admin@12345");

        mockMvc.perform(post("/responsible-entities/{id}/scopes/batch", entity.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[
                                  {"administrativePostId":%d},
                                  {"administrativePostId":%d},
                                  {"administrativePostId":%d}
                                ]}
                                """.formatted(geo.infulenePostId(), geo.machavaPostId(),
                                geo.infulenePostId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.added").value(0))
                .andExpect(jsonPath("$.conflicts.length()").value(1))
                .andExpect(jsonPath("$.conflicts[0].code").value("DUPLICATE_IN_BATCH"))
                .andExpect(jsonPath("$.conflicts[0].msg").exists())
                .andExpect(jsonPath("$.entity.scopes.length()").value(1));

        mockMvc.perform(post("/responsible-entities/{id}/scopes/batch", entity.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[
                                  {"administrativePostId":%d},
                                  {"administrativePostId":%d}
                                ]}
                                """.formatted(geo.infulenePostId(), geo.machavaPostId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.added").value(2))
                .andExpect(jsonPath("$.conflicts").isEmpty())
                .andExpect(jsonPath("$.entity.scopes.length()").value(3));

        String headEmail = userRepository.findById(entity.headUserId()).orElseThrow().getEmail();
        String headToken = login(headEmail, "Password1");
        MvcResult created = mockMvc.perform(post("/responsible-entities/{id}/derivations", entity.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + headToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Derivação HTTP Lote","description":"Teste",
                                 "contact":"840000000","active":true}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        Long derivationId = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("id").asLong();

        mockMvc.perform(post("/derivations/{id}/scopes/batch", derivationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + headToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scopes":[
                                  {"administrativePostId":%d},
                                  {"districtId":%d}
                                ]}
                                """.formatted(geo.infulenePostId(), geo.otherDistrictId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.added").value(0))
                .andExpect(jsonPath("$.conflicts.length()").value(1))
                .andExpect(jsonPath("$.conflicts[0].code").value("OUTSIDE_ENTITY_SCOPE"))
                .andExpect(jsonPath("$.derivation.scopes").isEmpty());
    }

    @Test
    void loginAndCurrentUserExposeRolePermissions() throws Exception {
        MvcResult login = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@zelaurbana.mz","password":"Admin@12345"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.permissions.length()").value(12))
                .andExpect(jsonPath("$.user.permissions[?(@ == 'MANAGE_USERS')]").exists())
                .andReturn();
        String token = objectMapper.readTree(login.getResponse().getContentAsString())
                .get("token").asString();

        mockMvc.perform(get("/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.permissions.length()").value(12));
    }

    @Test
    void territoryReadEndpointsReturnRealGeography() throws Exception {
        String token = login("admin@zelaurbana.mz", "Admin@12345");

        mockMvc.perform(get("/territories/provinces")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(11));

        mockMvc.perform(get("/territories/districts")
                        .param("provinceId", String.valueOf(geo.provinceId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists())
                .andExpect(jsonPath("$[0].provinceId").value(geo.provinceId()));

        mockMvc.perform(get("/territories/administrative-posts")
                        .param("districtId", String.valueOf(geo.districtId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].districtId").value(geo.districtId()));

        mockMvc.perform(get("/territories/neighborhoods")
                        .param("districtId", String.valueOf(geo.districtId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)]".formatted(geo.maioNeighborhoodId())).exists());
    }

    @Test
    void publicEndpointsAndCitizenOwnershipUseExpectedContract() throws Exception {
        Category category = createCategory("HTTP Pública");
        MvcResult registration = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Cidadã",
                                  "lastname": "Pública",
                                  "email": "cidada.publica@teste.mz",
                                  "contact": "840000001",
                                  "password": "Password1"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String citizenToken = objectMapper.readTree(registration.getResponse().getContentAsString())
                .get("token").asString();

        MvcResult created = mockMvc.perform(post("/occurrences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + citizenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Ocorrência da cidadã",
                                  "description": "Descrição visível publicamente",
                                  "categoryId": %d,
                                  "latitude": %s,
                                  "longitude": %s
                                }
                                """.formatted(category.getCategoryId(),
                                geo.maioLatitude(), geo.maioLongitude())))
                .andExpect(status().isCreated())
                .andReturn();
        String occurrenceId = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("occurrenceId").asString();

        mockMvc.perform(get("/occurrences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + citizenToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/occurrences/mine")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + citizenToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].occurrenceId").value(occurrenceId))
                .andExpect(jsonPath("$[0].routingIssue").doesNotExist());

        mockMvc.perform(get("/occurrences/mine"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/categories"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sem sessão\",\"description\":\"x\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/public/occurrences"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.occurrenceId == '%s')]".formatted(occurrenceId)).exists());

        mockMvc.perform(get("/public/occurrences/{id}", occurrenceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Ocorrência da cidadã"))
                .andExpect(jsonPath("$.routingIssue").doesNotExist());

        String adminToken = login("admin@zelaurbana.mz", "Admin@12345");
        mockMvc.perform(put("/occurrences/{id}/status", occurrenceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\",\"reason\":\"Nota interna\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/public/occurrences/{id}/history", occurrenceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].newStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[0].reason").doesNotExist())
                .andExpect(jsonPath("$[0].changedByName").doesNotExist());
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
