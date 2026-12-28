package mz.co.zelaurbana;

import java.util.List;

import org.junit.jupiter.api.Test;

import mz.co.zelaurbana.dto.DerivationRequest;
import mz.co.zelaurbana.dto.DerivationResponse;
import mz.co.zelaurbana.dto.EligibleEntityResponse;
import mz.co.zelaurbana.dto.ForwardOccurrenceRequest;
import mz.co.zelaurbana.dto.OccurrenceAssignmentResponse;
import mz.co.zelaurbana.dto.OccurrenceReferralResponse;
import mz.co.zelaurbana.dto.RespondAssignmentRequest;
import mz.co.zelaurbana.dto.RoleResponse;
import mz.co.zelaurbana.dto.SelectEntityRequest;
import mz.co.zelaurbana.dto.StatusHistoryResponse;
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
        User dispatcher = createUser("dispatcher@teste.mz", dispatcherRole.id(), null, null);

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
                new RespondAssignmentRequest(false, RefusalReason.OUTSIDE_COMPETENCE, " ")));
        assertThrows(BadRequestException.class, () -> assignmentService.respond(
                firstResponder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(false, RefusalReason.LACK_EQUIPMENT,
                        "Motivo legado não deve ser aceite")));
        assertEquals(AssignmentStatus.PENDING.name(), assignmentService
                .assignmentHistory(adminId, occurrenceId).get(0).status());

        Occurrence afterFirstRefusal = assignmentService.respond(firstResponder.getUserId(),
                occurrenceId, new RespondAssignmentRequest(false, RefusalReason.OUTSIDE_COMPETENCE,
                        "Fora da competência da entidade"));
        assertEquals(second.id(), afterFirstRefusal.getResponsibleEntity().getResponsibleId());
        List<OccurrenceAssignmentResponse> afterFirstHistory = assignmentService
                .assignmentHistory(adminId, occurrenceId);
        assertEquals(2, afterFirstHistory.size());
        assertEquals(AssignmentStatus.REFUSED.name(), afterFirstHistory.get(0).status());
        assertEquals(RefusalReason.OUTSIDE_COMPETENCE.name(), afterFirstHistory.get(0).refusalReason());
        assertEquals("Fora da competência da entidade", afterFirstHistory.get(0).refusalDetails());
        assertEquals(firstResponder.getUserId(), afterFirstHistory.get(0).respondedById());
        assertEquals(AssignmentStatus.PENDING.name(), afterFirstHistory.get(1).status());
        assertEquals(second.id(), afterFirstHistory.get(1).responsibleEntityId());

        List<EligibleEntityResponse> eligibleAfterFirstRefusal = assignmentService
                .eligibleEntities(adminId, occurrenceId);
        EligibleEntityResponse refusedCandidate = eligibleAfterFirstRefusal.stream()
                .filter(item -> item.id().equals(first.id())).findFirst().orElseThrow();
        assertTrue(refusedCandidate.refused());
        assertEquals(RefusalReason.OUTSIDE_COMPETENCE.name(), refusedCandidate.refusalReason());
        assertEquals("Fora da competência da entidade", refusedCandidate.refusalDetails());
        assertFalse(eligibleAfterFirstRefusal.stream()
                .filter(item -> item.id().equals(second.id())).findFirst().orElseThrow().refused());

        Occurrence afterSecondRefusal = assignmentService.respond(secondResponder.getUserId(),
                occurrenceId, new RespondAssignmentRequest(false, RefusalReason.INSUFFICIENT_INFORMATION,
                        "Faltam informações para actuar"));
        assertNull(afterSecondRefusal.getResponsibleEntity());
        assertNull(afterSecondRefusal.getDerivation());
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
    void acceptanceRoutesToMostSpecificDerivationAndCanBeForwardedWithinEntity() {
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

        User neighborhoodManager = managerFor(entity, neighborhoodDerivation.id(), "GestorBairro",
                "FORWARD_OCCURRENCE", "VIEW_DERIVATION_OCCURRENCES");
        User postManager = managerFor(entity, postDerivation.id(), "GestorPosto",
                "FORWARD_OCCURRENCE", "VIEW_DERIVATION_OCCURRENCES");
        RoleResponse viewerRole = createEntityRole(entity.id(), entity.headUserId(), "Membro",
                "VIEW_DERIVATION_OCCURRENCES");
        User neighborhoodViewer = createEntityUser(entity.headUserId(), entity.id(), "VisualizadorBairro",
                viewerRole.id(), neighborhoodDerivation.id());

        Occurrence occurrence = createOccurrenceAt(category, false);
        String occurrenceId = occurrence.getOccurrenceId();
        assignmentService.respond(responder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(true, null, null));
        Occurrence accepted = occurrenceService.getById(neighborhoodManager.getUserId(), occurrenceId);
        assertEquals(neighborhoodDerivation.id(), accepted.getDerivation().getDerivationId());
        assertNull(accepted.getRoutingIssue());

        assertThrows(ForbiddenException.class, () -> occurrenceService.getById(
                postManager.getUserId(), occurrenceId));
        assertThrows(ForbiddenException.class, () -> assignmentService.forward(
                neighborhoodViewer.getUserId(), occurrenceId,
                new ForwardOccurrenceRequest(postDerivation.id(), null, "Mudança", "Detalhe")));

        Occurrence forwarded = assignmentService.forward(neighborhoodManager.getUserId(), occurrenceId,
                new ForwardOccurrenceRequest(postDerivation.id(), null,
                        "Fora do âmbito do bairro", "Reencaminhado para o posto"));
        assertEquals(postDerivation.id(), forwarded.getDerivation().getDerivationId());
        assertNull(forwarded.getRoutingIssue());

        List<OccurrenceReferralResponse> referrals = assignmentService.referralHistory(
                postManager.getUserId(), occurrenceId);
        assertEquals(1, referrals.size());
        OccurrenceReferralResponse referral = referrals.get(0);
        assertEquals(entity.id(), referral.fromEntityId());
        assertEquals(neighborhoodDerivation.id(), referral.fromDerivationId());
        assertEquals(entity.id(), referral.toEntityId());
        assertEquals(postDerivation.id(), referral.toDerivationId());
        assertEquals("Fora do âmbito do bairro", referral.reason());
        assertEquals("Reencaminhado para o posto", referral.description());
        assertEquals(neighborhoodManager.getUserId(), referral.referredById());

        assertThrows(BadRequestException.class, () -> assignmentService.forward(
                postManager.getUserId(), occurrenceId,
                new ForwardOccurrenceRequest(postDerivation.id(), null, "Repetido", null)));
        assertThrows(ForbiddenException.class, () -> assignmentService.forward(
                neighborhoodManager.getUserId(), occurrenceId,
                new ForwardOccurrenceRequest(postDerivation.id(), null, "Sem acesso", null)));
    }

    @Test
    void routingReportsNoCompatibleDerivationWithoutAssigningInactiveDerivations() {
        Category category = createCategory("Limpeza");
        EntitySetup entity = createEntity("Entidade Sem Derivação Compatível", category.getCategoryId(),
                districtScope(geo.districtId()));
        User responder = responderFor(entity, "SemDerivacao");
        DerivationResponse postDerivation = createDerivation(entity.id(), entity.headUserId(), "Posto");
        derivationService.addScope(entity.headUserId(), postDerivation.id(),
                postScope(geo.infulenePostId()));
        DerivationResponse inactiveDerivation = derivationService.create(entity.headUserId(), entity.id(),
                new DerivationRequest("Inactiva", "Derivação desactivada", null, "840000000", false));
        derivationService.addScope(entity.headUserId(), inactiveDerivation.id(),
                postScope(geo.bunhicaPostId()));

        Occurrence occurrence = createOccurrenceAt(category, true);
        String occurrenceId = occurrence.getOccurrenceId();
        assignmentService.respond(responder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(true, null, null));
        Occurrence accepted = occurrenceService.getById(responder.getUserId(), occurrenceId);

        assertNull(accepted.getDerivation());
        assertEquals(RoutingIssue.NO_COMPATIBLE_DERIVATION, accepted.getRoutingIssue());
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
    void occurrenceVisibilityIsLimitedToAssignedDerivationWithoutHierarchyOrEntityHeadBypass() {
        Category category = createCategory("Transporte Público");
        EntitySetup entity = createEntity("Entidade Visibilidade", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup otherEntity = createEntity("Entidade Vizinha", category.getCategoryId(),
                districtScope(geo.otherDistrictId()));
        User responder = responderFor(entity, "Visibilidade");
        User otherEntityResponder = responderFor(otherEntity, "Vizinha");

        DerivationResponse parentDerivation = createDerivation(entity.id(), entity.headUserId(), "Distrito");
        derivationService.addScope(entity.headUserId(), parentDerivation.id(),
                districtScope(geo.districtId()));
        DerivationResponse childDerivation = derivationService.create(entity.headUserId(), entity.id(),
                new DerivationRequest("Bairro", "Derivação filha", parentDerivation.id(),
                        "840000000", true));
        derivationService.addScope(entity.headUserId(), childDerivation.id(),
                neighborhoodScope(geo.maioNeighborhoodId()));

        User parentManager = managerFor(entity, parentDerivation.id(), "GestorDistrito",
                "VIEW_DERIVATION_OCCURRENCES", "UPDATE_OCCURRENCE_STATUS");
        User childManager = managerFor(entity, childDerivation.id(), "GestorBairro",
                "VIEW_DERIVATION_OCCURRENCES", "UPDATE_OCCURRENCE_STATUS");
        RoleResponse noPermissionRole = createGlobalRole("SEM_PERMISSAO_VISIBILIDADE");
        User noPermissionUser = createUser("sem.permissao@teste.mz", noPermissionRole.id(), null, null);

        Occurrence occurrence = createOccurrenceAt(category, false);
        String occurrenceId = occurrence.getOccurrenceId();
        assignmentService.respond(responder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(true, null, null));
        Occurrence accepted = occurrenceService.getById(childManager.getUserId(), occurrenceId);
        assertEquals(childDerivation.id(), accepted.getDerivation().getDerivationId());

        assertTrue(occurrenceService.getAllOccurrences(childManager.getUserId()).stream()
                .anyMatch(item -> item.getOccurrenceId().equals(occurrenceId)));
        assertNotNull(occurrenceService.getById(childManager.getUserId(), occurrenceId));

        assertFalse(occurrenceService.getAllOccurrences(parentManager.getUserId()).stream()
                .anyMatch(item -> item.getOccurrenceId().equals(occurrenceId)));
        assertThrows(ForbiddenException.class, () -> occurrenceService.getById(
                parentManager.getUserId(), occurrenceId));
        assertThrows(ForbiddenException.class, () -> occurrenceService.getById(
                entity.headUserId(), occurrenceId));
        assertThrows(ForbiddenException.class, () -> occurrenceService.getById(
                responder.getUserId(), occurrenceId));
        assertThrows(ForbiddenException.class, () -> occurrenceService.getById(
                otherEntityResponder.getUserId(), occurrenceId));
        assertThrows(ForbiddenException.class, () -> occurrenceService.getAllOccurrences(
                noPermissionUser.getUserId()));

        UpdateOccurrenceRequest statusOnly = new UpdateOccurrenceRequest(
                null, null, null, null, null, null, OccurrenceStatus.IN_PROGRESS);
        assertThrows(ForbiddenException.class, () -> occurrenceService.updateOccurrence(
                parentManager.getUserId(), occurrenceId, statusOnly));
        assertThrows(ForbiddenException.class, () -> occurrenceService.updateOccurrence(
                responder.getUserId(), occurrenceId, statusOnly));
        assertThrows(ForbiddenException.class, () -> occurrenceService.updateOccurrence(
                childManager.getUserId(), occurrenceId,
                new UpdateOccurrenceRequest("Título", null, null, null, null, null, null)));

        Occurrence inProgress = occurrenceService.updateOccurrence(
                childManager.getUserId(), occurrenceId, statusOnly);
        assertEquals(OccurrenceStatus.IN_PROGRESS, inProgress.getStatus());

        Occurrence resolved = assignmentService.updateStatus(childManager.getUserId(), occurrenceId,
                new UpdateOccurrenceStatusRequest(OccurrenceStatus.RESOLVED, "Resposta concluída"));
        assertEquals(OccurrenceStatus.RESOLVED, resolved.getStatus());

        List<StatusHistoryResponse> history = assignmentService.statusHistory(
                childManager.getUserId(), occurrenceId);
        assertEquals(2, history.size());
        assertEquals("PENDING", history.get(0).lastStatus());
        assertEquals("IN_PROGRESS", history.get(0).newStatus());
        assertEquals(childManager.getUserId(), history.get(0).changedById());
        assertEquals("IN_PROGRESS", history.get(1).lastStatus());
        assertEquals("RESOLVED", history.get(1).newStatus());
        assertEquals("Resposta concluída", history.get(1).reason());
        assertEquals(childManager.getUserId(), history.get(1).changedById());
        assertThrows(ForbiddenException.class, () -> assignmentService.statusHistory(
                parentManager.getUserId(), occurrenceId));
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

        Occurrence occurrence = createOccurrenceAt(category, false);
        String occurrenceId = occurrence.getOccurrenceId();
        assignmentService.respond(responder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(true, null, null));
        Occurrence accepted = occurrenceService.getById(adminId, occurrenceId);
        assertEquals(derivation.id(), accepted.getDerivation().getDerivationId());

        Occurrence moved = occurrenceService.updateOccurrence(adminId, occurrenceId,
                new UpdateOccurrenceRequest(null, null, null, null,
                        geo.bunhicaLatitude(), geo.bunhicaLongitude(), null));
        assertEquals(entity.id(), moved.getResponsibleEntity().getResponsibleId());
        assertEquals(derivation.id(), moved.getDerivation().getDerivationId());
        assertNull(moved.getRoutingIssue());

        Occurrence recategorized = occurrenceService.updateOccurrence(adminId, occurrenceId,
                new UpdateOccurrenceRequest(null, null, null, newCategory.getCategoryId(),
                        null, null, null));
        assertNull(recategorized.getResponsibleEntity());
        assertNull(recategorized.getDerivation());
        List<OccurrenceAssignment> assignments = assignmentRepository
                .findByOccurrence_OccurrenceIdOrderByAssignmentIdAsc(occurrenceId);
        assertEquals(AssignmentStatus.CANCELLED, assignments.get(0).getStatus());
        assertTrue(assignments.stream().noneMatch(item -> item.getStatus() == AssignmentStatus.PENDING));
    }

    @Test
    void forwardingToAnotherEligibleEntityCreatesPendingAssignmentAndReferral() {
        Category category = createCategory("Vias Secundárias");
        EntitySetup first = createEntity("Entidade Origem", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup second = createEntity("Entidade Destino", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup ineligible = createEntity("Entidade Inelegível",
                createCategory("Categoria Alheia").getCategoryId(), districtScope(geo.districtId()));
        User firstResponder = responderFor(first, "Origem");
        User secondResponder = responderFor(second, "Destino");

        DerivationResponse firstDerivation = createDerivation(first.id(), first.headUserId(), "Origem D");
        derivationService.addScope(first.headUserId(), firstDerivation.id(),
                districtScope(geo.districtId()));
        DerivationResponse secondDerivation = createDerivation(second.id(), second.headUserId(), "Destino D");
        derivationService.addScope(second.headUserId(), secondDerivation.id(),
                districtScope(geo.districtId()));
        User firstManager = managerFor(first, firstDerivation.id(), "GestorOrigem",
                "FORWARD_OCCURRENCE", "VIEW_DERIVATION_OCCURRENCES");

        Occurrence occurrence = createOccurrenceAt(category, false);
        String occurrenceId = occurrence.getOccurrenceId();
        assignmentService.selectEntity(adminId, occurrenceId, new SelectEntityRequest(first.id()));
        assignmentService.respond(firstResponder.getUserId(), occurrenceId,
                new RespondAssignmentRequest(true, null, null));

        assertThrows(BadRequestException.class, () -> assignmentService.forward(
                firstManager.getUserId(), occurrenceId,
                new ForwardOccurrenceRequest(null, ineligible.id(), "Fora", "Entidade inelegível")));

        Occurrence forwarded = assignmentService.forward(firstManager.getUserId(), occurrenceId,
                new ForwardOccurrenceRequest(secondDerivation.id(), second.id(),
                        "Competência da outra entidade", "Reencaminhamento institucional"));
        assertEquals(second.id(), forwarded.getResponsibleEntity().getResponsibleId());
        assertNull(forwarded.getDerivation());
        assertNull(forwarded.getRoutingIssue());

        List<OccurrenceAssignmentResponse> assignments = assignmentService
                .assignmentHistory(adminId, occurrenceId);
        assertEquals(2, assignments.size());
        assertEquals(AssignmentStatus.ACCEPTED.name(), assignments.get(0).status());
        assertEquals(AssignmentStatus.PENDING.name(), assignments.get(1).status());
        assertEquals(second.id(), assignments.get(1).responsibleEntityId());
        assertEquals(firstManager.getUserId(), assignments.get(1).assignedById());

        List<OccurrenceReferralResponse> referrals = assignmentService
                .referralHistory(adminId, occurrenceId);
        assertEquals(1, referrals.size());
        assertEquals(first.id(), referrals.get(0).fromEntityId());
        assertEquals(firstDerivation.id(), referrals.get(0).fromDerivationId());
        assertEquals(second.id(), referrals.get(0).toEntityId());
        assertEquals(secondDerivation.id(), referrals.get(0).toDerivationId());
        assertEquals(firstManager.getUserId(), referrals.get(0).referredById());

        assertThrows(ForbiddenException.class, () -> occurrenceService.getById(
                firstManager.getUserId(), occurrenceId));

        Occurrence acceptedBySecond = assignmentService.respond(secondResponder.getUserId(),
                occurrenceId, new RespondAssignmentRequest(true, null, null));
        assertEquals(secondDerivation.id(), acceptedBySecond.getDerivation().getDerivationId());
        assertEquals(second.id(), acceptedBySecond.getResponsibleEntity().getResponsibleId());
        assertEquals(1, assignmentService.referralHistory(adminId, occurrenceId).size());
    }

    private User responderFor(EntitySetup entity, String label) {
        RoleResponse role = createEntityRole(entity.id(), entity.headUserId(),
                "Respondente " + label, "RESPOND_ASSIGNED_OCCURRENCE");
        return createEntityUser(entity.headUserId(), entity.id(), label, role.id(), null);
    }

    private User managerFor(EntitySetup entity, Long derivationId, String label, String... permissions) {
        RoleResponse role = createEntityRole(entity.id(), entity.headUserId(),
                "Gestor " + label, permissions);
        return createEntityUser(entity.headUserId(), entity.id(), label,
                role.id(), derivationId);
    }
}
