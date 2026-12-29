package mz.co.zelaurbana;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import mz.co.zelaurbana.dto.DerivationResponse;
import mz.co.zelaurbana.dto.RoleResponse;
import mz.co.zelaurbana.entity.AuditAction;
import mz.co.zelaurbana.entity.AuditLog;
import mz.co.zelaurbana.entity.Category;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.OccurrenceStatus;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.service.AuditService;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class AuditIntegrationTests extends InstitutionalIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AuditService auditService;

    @Test
    void auditRecordsAtLeastFiveDistinctActionsWithActorRelation() {
        Category category = createCategory("Auditoria Iluminação");
        EntitySetup entity = createEntity("Entidade Auditoria", category.getCategoryId(),
                districtScope(geo.districtId()));
        createDerivation(entity.id(), entity.headUserId(), "Derivação Auditoria");
        Occurrence occurrence = createOccurrenceAt(category, false);
        assignmentService.updateStatus(adminId, occurrence.getOccurrenceId(),
                new mz.co.zelaurbana.dto.UpdateOccurrenceStatusRequest(
                        OccurrenceStatus.IN_PROGRESS, "Em análise"));

        List<AuditLog> logs = auditService.search(adminId, null, null, null);
        Set<String> actions = logs.stream()
                .map(log -> log.getAction().name())
                .collect(Collectors.toSet());

        assertTrue(actions.contains(AuditAction.CATEGORY_CREATED.name()));
        assertTrue(actions.contains(AuditAction.ROLE_CREATED.name()));
        assertTrue(actions.contains(AuditAction.USER_CREATED.name()));
        assertTrue(actions.contains(AuditAction.ENTITY_CREATED.name()));
        assertTrue(actions.contains(AuditAction.DERIVATION_CREATED.name()));
        assertTrue(actions.contains(AuditAction.OCCURRENCE_CREATED.name()));
        assertTrue(actions.contains(AuditAction.OCCURRENCE_STATUS_CHANGED.name()));
        assertTrue(actions.size() >= 5);

        AuditLog categoryLog = logs.stream()
                .filter(log -> log.getAction() == AuditAction.CATEGORY_CREATED)
                .filter(log -> log.getAffectedEntity().equals("Category: " + category.getCategoryId()))
                .findFirst()
                .orElseThrow();
        assertNotNull(categoryLog.getActor());
        assertEquals(adminId, categoryLog.getActor().getUserId());
        assertEquals("Super Admin", categoryLog.getActorName());
        assertEquals("admin@zelaurbana.mz", categoryLog.getActorEmail());
        assertEquals("Criada categoria Auditoria Iluminação", categoryLog.getDetails());
        assertNotNull(categoryLog.getDateTime());
        assertFalse(categoryLog.getIpAddress().isBlank());

        AuditLog occurrenceLog = logs.stream()
                .filter(log -> log.getAction() == AuditAction.OCCURRENCE_CREATED)
                .filter(log -> log.getAffectedEntity()
                        .equals("Occurrence: " + occurrence.getOccurrenceId()))
                .findFirst()
                .orElseThrow();
        assertEquals(adminId, occurrenceLog.getActor().getUserId());
        assertTrue(occurrenceLog.getDetails().contains("Registada ocorrência"));
    }

    @Test
    void auditEndpointRequiresPermissionAndSupportsFilters() throws Exception {
        Category category = createCategory("Auditoria Endpoint");
        String adminToken = login("admin@zelaurbana.mz", "Admin@12345");

        mockMvc.perform(get("/audit-logs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.msg").value("Autenticação necessária"));

        mockMvc.perform(get("/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .param("action", "CATEGORY_CREATED")
                        .param("actorId", String.valueOf(adminId))
                        .param("affectedEntity", "Category: " + category.getCategoryId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].action").value("CATEGORY_CREATED"))
                .andExpect(jsonPath("$[0].actionLabel").value("Criação de categoria"))
                .andExpect(jsonPath("$[0].actorId").value(adminId))
                .andExpect(jsonPath("$[0].actorName").value("Super Admin"))
                .andExpect(jsonPath("$[0].actorEmail").value("admin@zelaurbana.mz"))
                .andExpect(jsonPath("$[0].details").value("Criada categoria Auditoria Endpoint"));

        mockMvc.perform(get("/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .param("action", "ACAO_INEXISTENTE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("Acção de auditoria inválida: ACAO_INEXISTENTE"));

        MvcResult registration = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Cidadão",
                                  "lastname": "Auditoria",
                                  "email": "cidadao.auditoria@teste.mz",
                                  "contact": "840000000",
                                  "password": "Password1"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String citizenToken = objectMapper.readTree(registration.getResponse().getContentAsString())
                .get("token").asString();

        mockMvc.perform(get("/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + citizenToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.msg").value("Permissão insuficiente: VIEW_AUDIT_LOGS"));
    }

    @Test
    void auditRecordsInstitutionalWorkflowActions() {
        Category category = createCategory("Auditoria Fluxo");
        EntitySetup entity = createEntity("Entidade Fluxo", category.getCategoryId(),
                districtScope(geo.districtId()));
        DerivationResponse derivation = createDerivation(entity.id(), entity.headUserId(),
                "Derivação Fluxo");
        derivationService.addScope(entity.headUserId(), derivation.id(),
                districtScope(geo.districtId()));
        RoleResponse responderRole = createEntityRole(entity.id(), entity.headUserId(), "Respondente",
                "RESPOND_ASSIGNED_OCCURRENCE", "UPDATE_OCCURRENCE_STATUS");
        User responder = createEntityUser(entity.headUserId(), entity.id(), "Respondente",
                responderRole.id(), derivation.id());

        Occurrence occurrence = createOccurrenceAt(category, false);
        assignmentService.respond(responder.getUserId(), occurrence.getOccurrenceId(),
                new mz.co.zelaurbana.dto.RespondAssignmentRequest(true, null, null));
        assignmentService.updateStatus(responder.getUserId(), occurrence.getOccurrenceId(),
                new mz.co.zelaurbana.dto.UpdateOccurrenceStatusRequest(
                        OccurrenceStatus.IN_PROGRESS, "A iniciar"));

        List<AuditLog> logs = auditService.search(adminId, null, null,
                "Occurrence: " + occurrence.getOccurrenceId());
        Set<AuditAction> actions = logs.stream()
                .map(AuditLog::getAction)
                .collect(Collectors.toSet());
        assertTrue(actions.contains(AuditAction.OCCURRENCE_CREATED));
        assertTrue(actions.contains(AuditAction.ASSIGNMENT_ACCEPTED));
        assertTrue(actions.contains(AuditAction.OCCURRENCE_STATUS_CHANGED));
        assertEquals(responder.getUserId(), logs.stream()
                .filter(log -> log.getAction() == AuditAction.ASSIGNMENT_ACCEPTED)
                .findFirst()
                .orElseThrow()
                .getActor()
                .getUserId());
    }

    @Test
    void auditPreservesActorSnapshotAfterUserDeletion() {
        RoleResponse role = createGlobalRole("AUDIT_TEMP", "VIEW_ALL_OCCURRENCES");
        User target = createUser("audit.delete@teste.mz", role.id(), null, null);
        authService.login("audit.delete@teste.mz", "Password1");

        List<AuditLog> beforeDelete = auditService.search(adminId, "USER_LOGIN",
                target.getUserId(), null);
        assertEquals(1, beforeDelete.size());

        userService.deleteUser(adminId, target.getUserId());

        List<AuditLog> afterDelete = auditService.search(adminId, "USER_LOGIN",
                target.getUserId(), null);
        assertTrue(afterDelete.isEmpty());

        List<AuditLog> loginLogs = auditService.search(adminId, "USER_LOGIN", null,
                "User: " + target.getUserId());
        assertEquals(1, loginLogs.size());
        AuditLog loginLog = loginLogs.get(0);
        assertNull(loginLog.getActor());
        assertEquals("Nome Teste", loginLog.getActorName());
        assertEquals("audit.delete@teste.mz", loginLog.getActorEmail());
        assertEquals(AuditAction.USER_LOGIN, loginLog.getAction());

        List<AuditLog> deletionLogs = auditService.search(adminId, "USER_DELETED", null,
                "User: " + target.getUserId());
        assertEquals(1, deletionLogs.size());
        assertEquals(adminId, deletionLogs.get(0).getActor().getUserId());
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
