package mz.co.zelaurbana;

import java.util.List;

import org.junit.jupiter.api.Test;

import mz.co.zelaurbana.dto.DerivationResponse;
import mz.co.zelaurbana.dto.EligibleEntityResponse;
import mz.co.zelaurbana.dto.OccurrenceAssignmentResponse;
import mz.co.zelaurbana.dto.OccurrenceResponse;
import mz.co.zelaurbana.dto.RespondAssignmentRequest;
import mz.co.zelaurbana.dto.RoleResponse;
import mz.co.zelaurbana.dto.SelectEntityRequest;
import mz.co.zelaurbana.dto.SelectTeamRequest;
import mz.co.zelaurbana.dto.StatusHistoryResponse;
import mz.co.zelaurbana.dto.TeamLeaderRequest;
import mz.co.zelaurbana.dto.TeamResponse;
import mz.co.zelaurbana.dto.UpdateOccurrenceRequest;
import mz.co.zelaurbana.dto.UpdateOccurrenceStatusRequest;
import mz.co.zelaurbana.entity.AssignmentStatus;
import mz.co.zelaurbana.entity.Category;
import mz.co.zelaurbana.entity.Derivation;
import mz.co.zelaurbana.entity.DerivationScope;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.OccurrenceAssignment;
import mz.co.zelaurbana.entity.OccurrenceStatus;
import mz.co.zelaurbana.entity.RefusalReason;
import mz.co.zelaurbana.entity.RoutingIssue;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ConflictException;
import mz.co.zelaurbana.exception.ForbiddenException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OccurrenceDistributionIntegrationTests extends InstitutionalIntegrationTest {

    @Test
    void zeroEligibleLeavesOccurrencePendingWithoutAssignment() {
        Category required = createCategory("Buracos");
        Category other = createCategory("Lixo");
        createEntity("Sem Categoria", other.getCategoryId(), districtScope(geo.districtId()));
        createEntity("Sem Território", required.getCategoryId(), districtScope(geo.otherDistrictId()));

        Occurrence occurrence = createOccurrenceAt(required, false);

        assertNull(occurrence.getResponsibleEntity());
        assertNull(occurrence.getDerivation());
        assertEquals(OccurrenceStatus.PENDING, occurrence.getStatus());
        assertTrue(assignmentService.assignmentHistory(adminId, occurrence.getOccurrenceId()).isEmpty());
        assertTrue(assignmentService.eligibleEntities(adminId, occurrence.getOccurrenceId()).isEmpty());
    }

    @Test
    void singleEligibleEntityIsAutomaticallyAssignedAndOnlyThatEntityCanRespond() {
        Category category = createCategory("Iluminação Pública");
        EntitySetup eligible = createEntity("Elegível", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup other = createEntity("Outra", category.getCategoryId(),
                districtScope(geo.otherDistrictId()));
        User responder = responderFor(eligible, "Elegível");
        User otherResponder = responderFor(other, "Outra");

        Occurrence occurrence = createOccurrenceAt(category, false);
        OccurrenceAssignmentResponse pending = assignmentService
                .assignmentHistory(adminId, occurrence.getOccurrenceId()).get(0);
        assertEquals(eligible.id(), occurrence.getResponsibleEntity().getResponsibleId());
        assertEquals(AssignmentStatus.PENDING.name(), pending.status());
        assertNull(pending.assignedById());

        assertThrows(ForbiddenException.class, () -> assignmentService.respond(
                otherResponder.getUserId(), occurrence.getOccurrenceId(),
                new RespondAssignmentRequest(true, null, null)));

        assignmentService.respond(responder.getUserId(), occurrence.getOccurrenceId(),
                new RespondAssignmentRequest(true, null, null));
        List<OccurrenceAssignmentResponse> history = assignmentService
                .assignmentHistory(responder.getUserId(), occurrence.getOccurrenceId());
        assertEquals(1, history.size());
        assertEquals(AssignmentStatus.ACCEPTED.name(), history.get(0).status());
        assertEquals(responder.getUserId(), history.get(0).respondedById());

        Occurrence accepted = occurrenceService.getById(responder.getUserId(), occurrence.getOccurrenceId());
        assertEquals(RoutingIssue.NO_COMPATIBLE_DERIVATION, accepted.getRoutingIssue());
        assertNull(accepted.getDerivation());
        assertNull(accepted.getTeam());
    }

    @Test
    void multipleEligibleEntitiesRequireAuthorizedManualSelection() {
        Category category = createCategory("Pavimentação");
        EntitySetup first = createEntity("Entidade Um", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup second = createEntity("Entidade Dois", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup ineligible = createEntity("Entidade Três", createCategory("Outra Categoria").getCategoryId(),
                districtScope(geo.districtId()));
        RoleResponse dispatcherRole = createGlobalRole("DISTRIBUIDOR_TESTE",
                "DISTRIBUTE_OCCURRENCE");
        User dispatcher = createUser("dispatcher@teste.mz", dispatcherRole.id(), null, null, null);

        Occurrence occurrence = createOccurrenceAt(category, false);
        assertNull(occurrence.getResponsibleEntity());
        assertTrue(assignmentService.assignmentHistory(adminId, occurrence.getOccurrenceId()).isEmpty());

        List<EligibleEntityResponse> eligible = assignmentService.eligibleEntities(
                dispatcher.getUserId(), occurrence.getOccurrenceId());
        assertEquals(2, eligible.size());
        assertTrue(eligible.stream().anyMatch(item -> item.id().equals(first.id())));
        assertTrue(eligible.stream().anyMatch(item -> item.id().equals(second.id())));

        assertThrows(ForbiddenException.class, () -> assignmentService.selectEntity(
                first.headUserId(), occurrence.getOccurrenceId(),
                new SelectEntityRequest(second.id())));
        assertThrows(BadRequestException.class, () -> assignmentService.selectEntity(
                dispatcher.getUserId(), occurrence.getOccurrenceId(),
                new SelectEntityRequest(ineligible.id())));

        Occurrence selected = assignmentService.selectEntity(dispatcher.getUserId(),
                occurrence.getOccurrenceId(), new SelectEntityRequest(second.id()));
        assertEquals(second.id(), selected.getResponsibleEntity().getResponsibleId());
        OccurrenceAssignmentResponse assignment = assignmentService
                .assignmentHistory(adminId, occurrence.getOccurrenceId()).get(0);
        assertEquals(AssignmentStatus.PENDING.name(), assignment.status());
        assertEquals(dispatcher.getUserId(), assignment.assignedById());

        assertThrows(ConflictException.class, () -> assignmentService.selectEntity(
                dispatcher.getUserId(), occurrence.getOccurrenceId(),
                new SelectEntityRequest(first.id())));
    }

    @Test
    void refusalRequiresReasonAndDetailsAndCanReturnToDistribution() {
        Category category = createCategory("Água Canalizada");
        EntitySetup first = createEntity("Entidade Recusa Um", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup second = createEntity("Entidade Recusa Dois", category.getCategoryId(),
                districtScope(geo.districtId()));
        User firstResponder = responderFor(first, "RecusaUm");
        User secondResponder = responderFor(second, "RecusaDois");

        Occurrence occurrence = createOccurrenceAt(category, false);
        String occurrenceId = occurrence.getOccurrenceId();
        assignmentService.selectEntity(adminId, occurrenceId, new SelectEntityRequest(first.id()));

        assertThrows(BadRequestException.class, () -> assignmentService.respond(
                firstResponder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(false, null, "Sem motivo")));
        assertThrows(BadRequestException.class, () -> assignmentService.respond(
                firstResponder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(false, RefusalReason.LACK_EQUIPMENT, " ")));
        assertEquals(AssignmentStatus.PENDING.name(), assignmentService
                .assignmentHistory(adminId, occurrenceId).get(0).status());

        Occurrence afterFirstRefusal = assignmentService.respond(firstResponder.getUserId(),
                occurrenceId, new RespondAssignmentRequest(false, RefusalReason.LACK_EQUIPMENT,
                        "Sem equipamento disponível"));
        assertEquals(second.id(), afterFirstRefusal.getResponsibleEntity().getResponsibleId());
        List<OccurrenceAssignmentResponse> afterFirstHistory = assignmentService
                .assignmentHistory(adminId, occurrenceId);
        assertEquals(2, afterFirstHistory.size());
        assertEquals(AssignmentStatus.REFUSED.name(), afterFirstHistory.get(0).status());
        assertEquals(RefusalReason.LACK_EQUIPMENT.name(), afterFirstHistory.get(0).refusalReason());
        assertEquals("Sem equipamento disponível", afterFirstHistory.get(0).refusalDetails());
        assertEquals(firstResponder.getUserId(), afterFirstHistory.get(0).respondedById());
        assertEquals(AssignmentStatus.PENDING.name(), afterFirstHistory.get(1).status());
        assertEquals(second.id(), afterFirstHistory.get(1).responsibleEntityId());

        List<EligibleEntityResponse> eligibleAfterFirstRefusal = assignmentService
                .eligibleEntities(adminId, occurrenceId);
        assertTrue(eligibleAfterFirstRefusal.stream()
                .filter(item -> item.id().equals(first.id())).findFirst().orElseThrow().refused());
        assertFalse(eligibleAfterFirstRefusal.stream()
                .filter(item -> item.id().equals(second.id())).findFirst().orElseThrow().refused());

        Occurrence afterSecondRefusal = assignmentService.respond(secondResponder.getUserId(),
                occurrenceId, new RespondAssignmentRequest(false, RefusalReason.TECHNICAL_LIMITATION,
                        "Sem competência técnica"));
        assertNull(afterSecondRefusal.getResponsibleEntity());
        assertNull(afterSecondRefusal.getDerivation());
        assertNull(afterSecondRefusal.getTeam());
        assertTrue(assignmentService.assignmentHistory(adminId, occurrenceId).stream()
                .noneMatch(item -> AssignmentStatus.PENDING.name().equals(item.status())));
        assertTrue(assignmentService.eligibleEntities(adminId, occurrenceId).stream()
                .allMatch(EligibleEntityResponse::refused));

        Occurrence manualReselection = assignmentService.selectEntity(adminId, occurrenceId,
                new SelectEntityRequest(first.id()));
        assertEquals(first.id(), manualReselection.getResponsibleEntity().getResponsibleId());
        List<OccurrenceAssignmentResponse> finalHistory = assignmentService
                .assignmentHistory(adminId, occurrenceId);
        assertEquals(3, finalHistory.size());
        assertEquals(AssignmentStatus.REFUSED.name(), finalHistory.get(0).status());
        assertEquals(AssignmentStatus.REFUSED.name(), finalHistory.get(1).status());
        assertEquals(AssignmentStatus.PENDING.name(), finalHistory.get(2).status());
        assertEquals(first.id(), finalHistory.get(2).responsibleEntityId());
        assertEquals(adminId, finalHistory.get(2).assignedById());
    }

    @Test
    void acceptanceRoutesToMostSpecificDerivationAndTriageSelectsTeam() {
        Category category = createCategory("Drenagem Pluvial");
        EntitySetup entity = createEntity("Entidade Encaminhamento", category.getCategoryId(),
                districtScope(geo.districtId()));
        User responder = responderFor(entity, "Encaminhamento");
        DerivationResponse postDerivation = createDerivation(entity.id(), entity.headUserId(), "Posto");
        derivationService.addScope(entity.headUserId(), postDerivation.id(),
                postScope(geo.infulenePostId()));
        DerivationResponse neighborhoodDerivation = createDerivation(entity.id(), entity.headUserId(), "Bairro");
        derivationService.addScope(entity.headUserId(), neighborhoodDerivation.id(),
                neighborhoodScope(geo.maioNeighborhoodId()));

        User manager = managerFor(entity, neighborhoodDerivation.id(), "GestorBairro",
                "TRIAGE_OCCURRENCE", "VIEW_DERIVATION_OCCURRENCES");
        User otherManager = managerFor(entity, postDerivation.id(), "GestorPosto",
                "TRIAGE_OCCURRENCE", "VIEW_DERIVATION_OCCURRENCES");
        RoleResponse memberRole = createEntityRole(entity.id(), entity.headUserId(), "Membro",
                "VIEW_TEAM_OCCURRENCES");
        User member = createEntityUser(entity.headUserId(), entity.id(), "MembroEquipa",
                memberRole.id(), neighborhoodDerivation.id(), null);
        TeamResponse firstTeam = createTeam(neighborhoodDerivation.id(), entity.headUserId(), "Equipa A");
        TeamResponse secondTeam = createTeam(neighborhoodDerivation.id(), entity.headUserId(), "Equipa B");
        TeamResponse foreignTeam = createTeam(postDerivation.id(), entity.headUserId(), "Equipa Posto");

        Occurrence occurrence = createOccurrenceAt(category, false);
        String occurrenceId = occurrence.getOccurrenceId();
        assignmentService.respond(responder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(true, null, null));
        Occurrence accepted = occurrenceService.getById(responder.getUserId(), occurrenceId);
        assertEquals(neighborhoodDerivation.id(), accepted.getDerivation().getDerivationId());
        assertNull(accepted.getRoutingIssue());
        assertNull(accepted.getTeam());

        assertThrows(BadRequestException.class, () -> assignmentService.selectTeam(
                manager.getUserId(), occurrenceId, new SelectTeamRequest(foreignTeam.id())));
        assertThrows(ForbiddenException.class, () -> assignmentService.selectTeam(
                otherManager.getUserId(), occurrenceId, new SelectTeamRequest(firstTeam.id())));
        assertThrows(ForbiddenException.class, () -> assignmentService.selectTeam(
                member.getUserId(), occurrenceId, new SelectTeamRequest(firstTeam.id())));

        Occurrence withFirstTeam = assignmentService.selectTeam(manager.getUserId(), occurrenceId,
                new SelectTeamRequest(firstTeam.id()));
        assertEquals(firstTeam.id(), withFirstTeam.getTeam().getTeamId());
        Occurrence withSecondTeam = assignmentService.selectTeam(manager.getUserId(), occurrenceId,
                new SelectTeamRequest(secondTeam.id()));
        assertEquals(secondTeam.id(), withSecondTeam.getTeam().getTeamId());
        List<mz.co.zelaurbana.dto.TeamAssignmentResponse> triageHistory = assignmentService
                .teamAssignmentHistory(manager.getUserId(), occurrenceId);
        assertEquals(2, triageHistory.size());
        assertEquals(firstTeam.id(), triageHistory.get(0).teamId());
        assertEquals(secondTeam.id(), triageHistory.get(1).teamId());
        assertEquals(manager.getUserId(), triageHistory.get(0).assignedById());
        assertEquals(manager.getUserId(), triageHistory.get(1).assignedById());

        assertThrows(ConflictException.class, () -> assignmentService.selectTeam(
                manager.getUserId(), occurrenceId, new SelectTeamRequest(secondTeam.id())));
        assertEquals(2, assignmentService.teamAssignmentHistory(manager.getUserId(), occurrenceId).size());
    }

    @Test
    void routingReportsNoCompatibleDerivationWithoutAssigningTeam() {
        Category category = createCategory("Limpeza");
        EntitySetup entity = createEntity("Entidade Sem Derivação Compatível", category.getCategoryId(),
                districtScope(geo.districtId()));
        User responder = responderFor(entity, "SemDerivacao");
        DerivationResponse postDerivation = createDerivation(entity.id(), entity.headUserId(), "Posto");
        derivationService.addScope(entity.headUserId(), postDerivation.id(),
                postScope(geo.infulenePostId()));
        User manager = managerFor(entity, postDerivation.id(), "GestorSemCobertura",
                "TRIAGE_OCCURRENCE", "VIEW_DERIVATION_OCCURRENCES");

        Occurrence occurrence = createOccurrenceAt(category, true);
        String occurrenceId = occurrence.getOccurrenceId();
        assignmentService.respond(responder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(true, null, null));
        Occurrence accepted = occurrenceService.getById(responder.getUserId(), occurrenceId);

        assertNull(accepted.getDerivation());
        assertNull(accepted.getTeam());
        assertEquals(RoutingIssue.NO_COMPATIBLE_DERIVATION, accepted.getRoutingIssue());
        assertThrows(BadRequestException.class, () -> assignmentService.selectTeam(
                manager.getUserId(), occurrenceId, new SelectTeamRequest(
                        createTeam(postDerivation.id(), entity.headUserId(), "Equipa Inutilizada").id())));
    }

    @Test
    void routingReportsAmbiguousDerivationWithoutArbitraryChoice() {
        Category category = createCategory("Sinalização");
        EntitySetup entity = createEntity("Entidade Ambigua", category.getCategoryId(),
                districtScope(geo.districtId()));
        User responder = responderFor(entity, "Ambigua");
        DerivationResponse first = createDerivation(entity.id(), entity.headUserId(), "Derivação A");
        DerivationResponse second = createDerivation(entity.id(), entity.headUserId(), "Derivação B");
        derivationService.addScope(entity.headUserId(), first.id(),
                neighborhoodScope(geo.maioNeighborhoodId()));

        Derivation secondEntity = derivationRepository.findById(second.id()).orElseThrow();
        DerivationScope duplicatedScope = territoryService.derivationScope(
                neighborhoodScope(geo.maioNeighborhoodId()));
        duplicatedScope.setDerivation(secondEntity);
        derivationScopeRepository.save(duplicatedScope);

        Occurrence occurrence = createOccurrenceAt(category, false);
        assignmentService.respond(responder.getUserId(), occurrence.getOccurrenceId(),
                new RespondAssignmentRequest(true, null, null));
        Occurrence accepted = occurrenceService.getById(responder.getUserId(), occurrence.getOccurrenceId());

        assertNull(accepted.getDerivation());
        assertEquals(RoutingIssue.AMBIGUOUS_DERIVATION, accepted.getRoutingIssue());
    }

    @Test
    void teamMembersSeeTeamOccurrencesAndLeadersUpdateStatusWithHistory() {
        Category category = createCategory("Transporte Público");
        EntitySetup entity = createEntity("Entidade Visibilidade", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup otherEntity = createEntity("Entidade Vizinha", category.getCategoryId(),
                districtScope(geo.otherDistrictId()));
        User responder = responderFor(entity, "Visibilidade");
        User otherEntityResponder = responderFor(otherEntity, "Vizinha");
        DerivationResponse derivation = createDerivation(entity.id(), entity.headUserId(), "Derivação");
        derivationService.addScope(entity.headUserId(), derivation.id(), districtScope(geo.districtId()));
        User manager = managerFor(entity, derivation.id(), "GestorVisibilidade",
                "TRIAGE_OCCURRENCE", "VIEW_DERIVATION_OCCURRENCES");

        TeamResponse team = createTeam(derivation.id(), entity.headUserId(), "Equipa Titular");
        TeamResponse otherTeam = createTeam(derivation.id(), entity.headUserId(), "Equipa Vizinha");
        RoleResponse leaderRole = createEntityRole(entity.id(), entity.headUserId(), "ChefeEquipa",
                "VIEW_TEAM_OCCURRENCES", "UPDATE_OCCURRENCE_STATUS");
        RoleResponse memberRole = createEntityRole(entity.id(), entity.headUserId(), "MembroEquipa",
                "VIEW_TEAM_OCCURRENCES");
        User leader = createEntityUser(entity.headUserId(), entity.id(), "LíderVisibilidade",
                leaderRole.id(), null, team.id());
        teamService.assignLeader(entity.headUserId(), team.id(), new TeamLeaderRequest(leader.getUserId()));
        User member = createEntityUser(entity.headUserId(), entity.id(), "MembroVisibilidade",
                memberRole.id(), null, team.id());
        User otherTeamMember = createEntityUser(entity.headUserId(), entity.id(), "MembroOutraEquipa",
                memberRole.id(), null, otherTeam.id());
        User otherLeader = createEntityUser(entity.headUserId(), entity.id(), "LíderOutraEquipa",
                leaderRole.id(), null, otherTeam.id());
        RoleResponse noPermissionRole = createGlobalRole("SEM_PERMISSAO_VISIBILIDADE");
        User noPermissionUser = createUser("sem.permissao@teste.mz", noPermissionRole.id(), null, null, null);

        Occurrence occurrence = createOccurrenceAt(category, false);
        String occurrenceId = occurrence.getOccurrenceId();
        assignmentService.respond(responder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(true, null, null));
        assignmentService.selectTeam(manager.getUserId(), occurrenceId, new SelectTeamRequest(team.id()));

        assertTrue(occurrenceService.getAllOccurrences(member.getUserId()).stream()
                .anyMatch(item -> item.getOccurrenceId().equals(occurrenceId)));
        assertNotNull(occurrenceService.getById(member.getUserId(), occurrenceId));
        assertTrue(occurrenceService.getAllOccurrences(leader.getUserId()).stream()
                .anyMatch(item -> item.getOccurrenceId().equals(occurrenceId)));
        assertNotNull(occurrenceService.getById(manager.getUserId(), occurrenceId));
        assertNotNull(occurrenceService.getById(responder.getUserId(), occurrenceId));
        assertNotNull(occurrenceService.getById(entity.headUserId(), occurrenceId));
        assertNotNull(occurrenceService.getById(adminId, occurrenceId));

        assertFalse(occurrenceService.getAllOccurrences(otherTeamMember.getUserId()).stream()
                .anyMatch(item -> item.getOccurrenceId().equals(occurrenceId)));
        assertThrows(ForbiddenException.class, () -> occurrenceService.getById(
                otherTeamMember.getUserId(), occurrenceId));
        assertFalse(occurrenceService.getAllOccurrences(otherEntityResponder.getUserId()).stream()
                .anyMatch(item -> item.getOccurrenceId().equals(occurrenceId)));
        assertThrows(ForbiddenException.class, () -> occurrenceService.getById(
                otherEntityResponder.getUserId(), occurrenceId));
        assertThrows(ForbiddenException.class, () -> occurrenceService.getAllOccurrences(
                noPermissionUser.getUserId()));

        UpdateOccurrenceRequest statusOnly = new UpdateOccurrenceRequest(
                null, null, null, null, null, null, OccurrenceStatus.IN_PROGRESS);
        assertThrows(ForbiddenException.class, () -> occurrenceService.updateOccurrence(
                member.getUserId(), occurrenceId, statusOnly));
        assertThrows(ForbiddenException.class, () -> occurrenceService.updateOccurrence(
                otherLeader.getUserId(), occurrenceId, statusOnly));
        assertThrows(ForbiddenException.class, () -> occurrenceService.updateOccurrence(
                leader.getUserId(), occurrenceId,
                new UpdateOccurrenceRequest("Título", null, null, null, null, null, null)));

        Occurrence inProgress = occurrenceService.updateOccurrence(
                leader.getUserId(), occurrenceId, statusOnly);
        assertEquals(OccurrenceStatus.IN_PROGRESS, inProgress.getStatus());

        Occurrence resolved = assignmentService.updateStatus(leader.getUserId(), occurrenceId,
                new UpdateOccurrenceStatusRequest(OccurrenceStatus.RESOLVED, "Trabalho concluído"));
        assertEquals(OccurrenceStatus.RESOLVED, resolved.getStatus());

        List<StatusHistoryResponse> history = assignmentService.statusHistory(
                member.getUserId(), occurrenceId);
        assertEquals(2, history.size());
        assertEquals("PENDING", history.get(0).lastStatus());
        assertEquals("IN_PROGRESS", history.get(0).newStatus());
        assertEquals(leader.getUserId(), history.get(0).changedById());
        assertEquals("IN_PROGRESS", history.get(1).lastStatus());
        assertEquals("RESOLVED", history.get(1).newStatus());
        assertEquals("Trabalho concluído", history.get(1).reason());
        assertEquals(leader.getUserId(), history.get(1).changedById());
        assertThrows(ForbiddenException.class, () -> assignmentService.statusHistory(
                otherTeamMember.getUserId(), occurrenceId));
    }

    @Test
    void changesToDetailsReevaluateEntityEligibilityAndRouting() {
        Category category = createCategory("Mobiliário Urbano");
        Category newCategory = createCategory("Outra Actuação");
        EntitySetup entity = createEntity("Entidade Edição", category.getCategoryId(),
                districtScope(geo.districtId()));
        User responder = responderFor(entity, "Edicao");
        DerivationResponse derivation = createDerivation(entity.id(), entity.headUserId(), "Derivação Geral");
        derivationService.addScope(entity.headUserId(), derivation.id(), districtScope(geo.districtId()));
        User manager = managerFor(entity, derivation.id(), "GestorEdicao",
                "TRIAGE_OCCURRENCE", "VIEW_DERIVATION_OCCURRENCES");
        TeamResponse team = createTeam(derivation.id(), entity.headUserId(), "Equipa Edição");

        Occurrence occurrence = createOccurrenceAt(category, false);
        String occurrenceId = occurrence.getOccurrenceId();
        assignmentService.respond(responder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(true, null, null));
        assignmentService.selectTeam(manager.getUserId(), occurrenceId, new SelectTeamRequest(team.id()));

        Occurrence moved = occurrenceService.updateOccurrence(adminId, occurrenceId,
                new UpdateOccurrenceRequest(null, null, null, null,
                        geo.bunhicaLatitude(), geo.bunhicaLongitude(), null));
        assertEquals(entity.id(), moved.getResponsibleEntity().getResponsibleId());
        assertEquals(derivation.id(), moved.getDerivation().getDerivationId());
        assertNull(moved.getTeam());
        assertNull(moved.getRoutingIssue());

        Occurrence recategorized = occurrenceService.updateOccurrence(adminId, occurrenceId,
                new UpdateOccurrenceRequest(null, null, null, newCategory.getCategoryId(),
                        null, null, null));
        assertNull(recategorized.getResponsibleEntity());
        assertNull(recategorized.getDerivation());
        assertNull(recategorized.getTeam());
        List<OccurrenceAssignment> assignments = assignmentRepository
                .findByOccurrence_OccurrenceIdOrderByAssignmentIdAsc(occurrenceId);
        assertEquals(AssignmentStatus.CANCELLED, assignments.get(0).getStatus());
        assertTrue(assignments.stream().noneMatch(item -> item.getStatus() == AssignmentStatus.PENDING));
    }

    private User responderFor(EntitySetup entity, String label) {
        RoleResponse role = createEntityRole(entity.id(), entity.headUserId(),
                "Respondente " + label, "RESPOND_ASSIGNED_OCCURRENCE");
        return createEntityUser(entity.headUserId(), entity.id(), label, role.id(), null, null);
    }

    private User managerFor(EntitySetup entity, Long derivationId, String label, String... permissions) {
        RoleResponse role = createEntityRole(entity.id(), entity.headUserId(),
                "Gestor " + label, permissions);
        return createEntityUser(entity.headUserId(), entity.id(), label,
                role.id(), derivationId, null);
    }
}
