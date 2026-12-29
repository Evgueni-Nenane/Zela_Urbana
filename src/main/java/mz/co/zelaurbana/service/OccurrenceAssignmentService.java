package mz.co.zelaurbana.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.dto.EligibleEntityResponse;
import mz.co.zelaurbana.dto.ForwardOccurrenceRequest;
import mz.co.zelaurbana.dto.OccurrenceAssignmentResponse;
import mz.co.zelaurbana.dto.OccurrenceReferralResponse;
import mz.co.zelaurbana.dto.RespondAssignmentRequest;
import mz.co.zelaurbana.dto.SelectEntityRequest;
import mz.co.zelaurbana.dto.StatusHistoryResponse;
import mz.co.zelaurbana.dto.UpdateOccurrenceStatusRequest;
import mz.co.zelaurbana.entity.AssignmentStatus;
import mz.co.zelaurbana.entity.AuditAction;
import mz.co.zelaurbana.entity.Derivation;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.OccurrenceAssignment;
import mz.co.zelaurbana.entity.OccurrenceReferral;
import mz.co.zelaurbana.entity.OccurrenceStatus;
import mz.co.zelaurbana.entity.ResponsibleEntity;
import mz.co.zelaurbana.entity.StatusHistory;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ConflictException;
import mz.co.zelaurbana.exception.ForbiddenException;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.DerivationRepository;
import mz.co.zelaurbana.repository.OccurrenceAssignmentRepository;
import mz.co.zelaurbana.repository.OccurrenceReferralRepository;
import mz.co.zelaurbana.repository.OccurrenceRepository;
import mz.co.zelaurbana.repository.ResponsibleEntityRepository;
import mz.co.zelaurbana.repository.StatusHistoryRepository;

/**
 * Distribuição institucional, resposta das entidades, reencaminhamento
 * entre derivações/entidades e histórico de estados.
 */
@Service
public class OccurrenceAssignmentService {

    private static final int REFUSAL_DETAILS_MAX_LENGTH = 1000;
    private static final int STATUS_REASON_MAX_LENGTH = 255;
    private static final int REFERRAL_REASON_MAX_LENGTH = 255;
    private static final int REFERRAL_DESCRIPTION_MAX_LENGTH = 1000;
    private static final String DEFAULT_STATUS_REASON = "Actualização de estado";

    private final OccurrenceRepository occurrenceRepository;
    private final OccurrenceAssignmentRepository assignmentRepository;
    private final OccurrenceReferralRepository referralRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final DerivationRepository derivationRepository;
    private final ResponsibleEntityRepository responsibleEntityRepository;
    private final OccurrenceEligibilityService eligibilityService;
    private final AccessService accessService;
    private final AuditService auditService;

    public OccurrenceAssignmentService(OccurrenceRepository occurrenceRepository,
            OccurrenceAssignmentRepository assignmentRepository,
            OccurrenceReferralRepository referralRepository,
            StatusHistoryRepository statusHistoryRepository,
            DerivationRepository derivationRepository,
            ResponsibleEntityRepository responsibleEntityRepository,
            OccurrenceEligibilityService eligibilityService,
            AccessService accessService,
            AuditService auditService) {
        this.occurrenceRepository = occurrenceRepository;
        this.assignmentRepository = assignmentRepository;
        this.referralRepository = referralRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.derivationRepository = derivationRepository;
        this.responsibleEntityRepository = responsibleEntityRepository;
        this.eligibilityService = eligibilityService;
        this.accessService = accessService;
        this.auditService = auditService;
    }

    @Transactional
    public void autoDistribute(Occurrence occurrence) {
        List<ResponsibleEntity> candidates = eligibilityService.eligibleEntitiesExcludingRefused(occurrence);
        if (candidates.size() == 1) {
            assignEntity(occurrence, candidates.get(0), null);
        }
    }

    @Transactional
    public boolean hasAcceptedAssignment(String occurrenceId) {
        return assignmentRepository
                .findFirstByOccurrence_OccurrenceIdOrderByAssignmentIdDesc(occurrenceId)
                .map(assignment -> assignment.getStatus() == AssignmentStatus.ACCEPTED)
                .orElse(false);
    }

    @Transactional
    public Occurrence redistribute(Long actorId, String occurrenceId) {
        User actor = accessService.requirePermission(actorId, Permissions.DISTRIBUTE_OCCURRENCE);
        Occurrence occurrence = findOccurrence(occurrenceId);
        ensureAwaitingDistribution(occurrence);
        autoDistribute(occurrence);
        ResponsibleEntity assigned = occurrence.getResponsibleEntity();
        auditService.record(actor, AuditAction.OCCURRENCE_REDISTRIBUTED,
                "Occurrence: " + occurrenceId,
                assigned == null
                        ? "Redistribuída ocorrência sem entidade elegível"
                        : "Redistribuída ocorrência para " + assigned.getName());
        return occurrence;
    }

    @Transactional(readOnly = true)
    public List<EligibleEntityResponse> eligibleEntities(Long actorId, String occurrenceId) {
        accessService.requirePermission(actorId, Permissions.DISTRIBUTE_OCCURRENCE);
        Occurrence occurrence = findOccurrence(occurrenceId);
        java.util.Map<Long, OccurrenceAssignment> refusals = new java.util.HashMap<>();
        assignmentRepository.findByOccurrence_OccurrenceIdOrderByAssignmentIdAsc(occurrenceId)
                .stream()
                .filter(assignment -> assignment.getStatus() == AssignmentStatus.REFUSED)
                .forEach(assignment -> refusals.put(
                        assignment.getResponsibleEntity().getResponsibleId(), assignment));
        return eligibilityService.eligibleEntities(occurrence).stream()
                .map(entity -> {
                    OccurrenceAssignment refusal = refusals.get(entity.getResponsibleId());
                    return new EligibleEntityResponse(
                            entity.getResponsibleId(),
                            entity.getName(),
                            refusal != null,
                            refusal == null || refusal.getRefusalReason() == null
                                    ? null : refusal.getRefusalReason().name(),
                            refusal == null ? null : refusal.getRefusalDetails());
                })
                .toList();
    }

    @Transactional
    public Occurrence selectEntity(Long actorId, String occurrenceId, SelectEntityRequest request) {
        User actor = accessService.requirePermission(actorId, Permissions.DISTRIBUTE_OCCURRENCE);
        Occurrence occurrence = findOccurrence(occurrenceId);
        ensureAwaitingDistribution(occurrence);
        if (request == null || request.responsibleEntityId() == null) {
            throw new BadRequestException("O campo 'responsibleEntityId' é obrigatório");
        }
        ResponsibleEntity entity = responsibleEntityRepository.findById(request.responsibleEntityId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Entidade responsável não encontrada: " + request.responsibleEntityId()));
        if (!eligibilityService.isEligible(entity, occurrence)) {
            throw new BadRequestException("A entidade seleccionada não é elegível para esta ocorrência");
        }
        assignEntity(occurrence, entity, actor);
        auditService.record(actor, AuditAction.OCCURRENCE_ASSIGNED,
                "Occurrence: " + occurrenceId,
                "Atribuída ocorrência à entidade " + entity.getName());
        return occurrence;
    }

    @Transactional
    public Occurrence respond(Long actorId, String occurrenceId, RespondAssignmentRequest request) {
        User actor = accessService.requirePermission(actorId, Permissions.RESPOND_ASSIGNED_OCCURRENCE);
        Occurrence occurrence = findOccurrence(occurrenceId);
        OccurrenceAssignment assignment = assignmentRepository
                .findFirstByOccurrence_OccurrenceIdAndStatusOrderByAssignmentIdDesc(
                        occurrenceId, AssignmentStatus.PENDING)
                .orElseThrow(() -> new BadRequestException(
                        "Não existe atribuição pendente de resposta para esta ocorrência"));
        if (actor.getResponsibleEntity() == null || !actor.getResponsibleEntity().getResponsibleId()
                .equals(assignment.getResponsibleEntity().getResponsibleId())) {
            throw new ForbiddenException("Apenas a entidade responsável pode responder a esta atribuição");
        }
        if (request == null) {
            throw new BadRequestException("Dados da resposta são obrigatórios");
        }

        LocalDateTime now = LocalDateTime.now();
        assignment.setRespondedBy(actor);
        assignment.setRespondedAt(now);
        if (request.accepted()) {
            assignment.setStatus(AssignmentStatus.ACCEPTED);
            assignment.setRefusalReason(null);
            assignment.setRefusalDetails(null);
            assignmentRepository.save(assignment);

            routeDerivation(occurrence, assignment.getRequestedDerivation());
            occurrence.setLastUpdateDate(now);
            occurrenceRepository.save(occurrence);
            auditService.record(actor, AuditAction.ASSIGNMENT_ACCEPTED,
                    "Occurrence: " + occurrenceId,
                    "Aceite pela entidade " + assignment.getResponsibleEntity().getName());
            return occurrence;
        }

        if (request.reason() == null) {
            throw new BadRequestException("O motivo da recusa é obrigatório");
        }
        if (request.reason().isLegacy()) {
            throw new BadRequestException("O motivo de recusa indicado não é válido");
        }
        String details = requiredText(request.details(), "details", REFUSAL_DETAILS_MAX_LENGTH);
        assignment.setStatus(AssignmentStatus.REFUSED);
        assignment.setRefusalReason(request.reason());
        assignment.setRefusalDetails(details);
        assignmentRepository.save(assignment);

        occurrence.setResponsibleEntity(null);
        occurrence.setDerivation(null);
        occurrence.setRoutingIssue(null);
        occurrence.setLastUpdateDate(now);
        autoDistribute(occurrence);
        occurrenceRepository.save(occurrence);
        auditService.record(actor, AuditAction.ASSIGNMENT_REFUSED,
                "Occurrence: " + occurrenceId,
                "Recusada pela entidade " + assignment.getResponsibleEntity().getName()
                        + " (" + request.reason().name() + ")");
        return occurrence;
    }

    @Transactional
    public Occurrence forward(Long actorId, String occurrenceId, ForwardOccurrenceRequest request) {
        User actor = accessService.findActor(actorId);
        Occurrence occurrence = findOccurrence(occurrenceId);
        boolean globalManager = accessService.hasPermission(actor, Permissions.MANAGE_OCCURRENCES);
        if (!globalManager) {
            if (!accessService.hasPermission(actor, Permissions.FORWARD_OCCURRENCE)) {
                throw new ForbiddenException("Permissão insuficiente: " + Permissions.FORWARD_OCCURRENCE);
            }
            if (actor.getDerivation() == null || occurrence.getDerivation() == null
                    || !actor.getDerivation().getDerivationId()
                            .equals(occurrence.getDerivation().getDerivationId())) {
                throw new ForbiddenException(
                        "Apenas a derivação responsável pode reencaminhar esta ocorrência");
            }
        }
        if (request == null) {
            throw new BadRequestException("Dados do reencaminhamento são obrigatórios");
        }
        ResponsibleEntity fromEntity = occurrence.getResponsibleEntity();
        if (fromEntity == null) {
            throw new BadRequestException("A ocorrência não tem entidade responsável");
        }
        if (!hasAcceptedAssignment(occurrenceId)) {
            throw new ConflictException("A ocorrência ainda não foi aceite pela entidade responsável");
        }

        String reason = requiredText(request.reason(), "reason", REFERRAL_REASON_MAX_LENGTH);
        String description = optionalText(request.description(), "description",
                REFERRAL_DESCRIPTION_MAX_LENGTH);
        Long destinationDerivationId = request.destinationDerivationId();
        Long destinationEntityId = request.destinationEntityId();
        if (destinationDerivationId == null && destinationEntityId == null) {
            throw new BadRequestException("Indique a derivação ou a entidade de destino");
        }

        if (destinationEntityId != null
                && !destinationEntityId.equals(fromEntity.getResponsibleId())) {
            return forwardToEntity(actor, occurrence, fromEntity, destinationEntityId,
                    destinationDerivationId, reason, description);
        }

        if (destinationDerivationId == null) {
            throw new BadRequestException("Indique a derivação de destino");
        }
        Derivation destination = findDerivation(destinationDerivationId);
        if (!destination.getResponsibleEntity().getResponsibleId()
                .equals(fromEntity.getResponsibleId())) {
            throw new BadRequestException("A derivação de destino pertence a outra entidade");
        }
        if (!destination.isActive()) {
            throw new BadRequestException("A derivação de destino está inactiva");
        }
        if (occurrence.getDerivation() != null && occurrence.getDerivation().getDerivationId()
                .equals(destination.getDerivationId())) {
            throw new BadRequestException("A ocorrência já está atribuída a esta derivação");
        }

        LocalDateTime now = LocalDateTime.now();
        saveReferral(occurrence, fromEntity, occurrence.getDerivation(),
                fromEntity, destination, reason, description, actor, now);
        occurrence.setDerivation(destination);
        occurrence.setRoutingIssue(null);
        occurrence.setLastUpdateDate(now);
        Occurrence saved = occurrenceRepository.save(occurrence);
        auditService.record(actor, AuditAction.OCCURRENCE_FORWARDED,
                "Occurrence: " + occurrenceId,
                "Reencaminhada para a derivação " + destination.getName());
        return saved;
    }

    private Occurrence forwardToEntity(User actor, Occurrence occurrence, ResponsibleEntity fromEntity,
            Long destinationEntityId, Long destinationDerivationId,
            String reason, String description) {
        ResponsibleEntity destinationEntity = responsibleEntityRepository
                .findById(destinationEntityId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Entidade responsável não encontrada: " + destinationEntityId));
        if (!eligibilityService.isEligible(destinationEntity, occurrence)) {
            throw new BadRequestException("A entidade de destino não é elegível para esta ocorrência");
        }
        if (eligibilityService.refusedEntityIds(occurrence)
                .contains(destinationEntity.getResponsibleId())) {
            throw new BadRequestException("A entidade de destino já recusou esta ocorrência");
        }
        Derivation requestedDerivation = null;
        if (destinationDerivationId != null) {
            requestedDerivation = findDerivation(destinationDerivationId);
            if (!requestedDerivation.getResponsibleEntity().getResponsibleId()
                    .equals(destinationEntity.getResponsibleId())) {
                throw new BadRequestException("A derivação de destino não pertence à entidade indicada");
            }
            if (!requestedDerivation.isActive()) {
                throw new BadRequestException("A derivação de destino está inactiva");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        saveReferral(occurrence, fromEntity, occurrence.getDerivation(),
                destinationEntity, requestedDerivation, reason, description, actor, now);

        occurrence.setResponsibleEntity(destinationEntity);
        occurrence.setDerivation(null);
        occurrence.setRoutingIssue(null);
        occurrence.setLastUpdateDate(now);
        occurrenceRepository.save(occurrence);

        OccurrenceAssignment assignment = new OccurrenceAssignment();
        assignment.setOccurrence(occurrence);
        assignment.setResponsibleEntity(destinationEntity);
        assignment.setRequestedDerivation(requestedDerivation);
        assignment.setAssignedBy(actor);
        assignment.setAssignedAt(now);
        assignment.setStatus(AssignmentStatus.PENDING);
        assignmentRepository.save(assignment);
        auditService.record(actor, AuditAction.OCCURRENCE_FORWARDED,
                "Occurrence: " + occurrence.getOccurrenceId(),
                "Reencaminhada para a entidade " + destinationEntity.getName());
        return occurrence;
    }

    @Transactional
    public Occurrence updateStatus(Long actorId, String occurrenceId, UpdateOccurrenceStatusRequest request) {
        User actor = accessService.findActor(actorId);
        Occurrence occurrence = findOccurrence(occurrenceId);
        if (request == null) {
            throw new BadRequestException("Dados da actualização de estado são obrigatórios");
        }
        return changeStatus(actor, occurrence, request.status(), request.reason());
    }

    @Transactional
    public Occurrence changeStatus(User actor, Occurrence occurrence, OccurrenceStatus status, String reason) {
        if (status == null) {
            throw new BadRequestException("O campo 'status' é obrigatório");
        }
        boolean globalManager = accessService.hasPermission(actor, Permissions.MANAGE_OCCURRENCES);
        boolean derivationManager = accessService.hasPermission(actor, Permissions.UPDATE_OCCURRENCE_STATUS)
                && actor.getDerivation() != null
                && occurrence.getDerivation() != null
                && actor.getDerivation().getDerivationId()
                        .equals(occurrence.getDerivation().getDerivationId());
        if (!globalManager && !derivationManager) {
            throw new ForbiddenException("Sem permissão para actualizar o estado desta ocorrência");
        }
        if (occurrence.getStatus() == status) {
            throw new BadRequestException("A ocorrência já se encontra no estado indicado");
        }

        String finalReason = reason == null || reason.isBlank()
                ? DEFAULT_STATUS_REASON
                : requiredText(reason, "reason", STATUS_REASON_MAX_LENGTH);
        LocalDateTime now = LocalDateTime.now();
        StatusHistory history = new StatusHistory();
        history.setLastStatus(occurrence.getStatus().name());
        history.setNewStatus(status.name());
        history.setReason(finalReason);
        history.setChangeDate(now);
        history.setChangedBy(actor);
        history.setOccurrence(occurrence);
        statusHistoryRepository.save(history);

        occurrence.setStatus(status);
        occurrence.setLastUpdateDate(now);
        Occurrence saved = occurrenceRepository.save(occurrence);
        auditService.record(actor, AuditAction.OCCURRENCE_STATUS_CHANGED,
                "Occurrence: " + occurrence.getOccurrenceId(),
                "Estado: " + history.getLastStatus() + " -> " + history.getNewStatus());
        return saved;
    }

    @Transactional
    public void resetAndRedistribute(Occurrence occurrence, User actor) {
        assignmentRepository
                .findFirstByOccurrence_OccurrenceIdAndStatusOrderByAssignmentIdDesc(
                        occurrence.getOccurrenceId(), AssignmentStatus.PENDING)
                .ifPresent(pending -> {
                    pending.setStatus(AssignmentStatus.CANCELLED);
                    pending.setRespondedBy(actor);
                    pending.setRespondedAt(LocalDateTime.now());
                    assignmentRepository.save(pending);
                });
        occurrence.setResponsibleEntity(null);
        occurrence.setDerivation(null);
        occurrence.setRoutingIssue(null);
        occurrenceRepository.save(occurrence);
        autoDistribute(occurrence);
    }

    @Transactional
    public void reevaluateAfterDetailsChange(Occurrence occurrence, User actor, boolean locationChanged) {
        if (occurrence.getResponsibleEntity() != null
                && hasAcceptedAssignment(occurrence.getOccurrenceId())) {
            if (!eligibilityService.isEligible(occurrence.getResponsibleEntity(), occurrence)) {
                cancelAcceptedAssignment(occurrence);
                occurrence.setResponsibleEntity(null);
                occurrence.setDerivation(null);
                occurrence.setRoutingIssue(null);
                occurrence.setLastUpdateDate(LocalDateTime.now());
                occurrenceRepository.save(occurrence);
                autoDistribute(occurrence);
                return;
            }
            if (locationChanged) {
                rerouteAfterLocationChange(occurrence);
            }
            return;
        }
        resetAndRedistribute(occurrence, actor);
    }

    @Transactional
    public void rerouteAfterLocationChange(Occurrence occurrence) {
        if (occurrence.getResponsibleEntity() == null) {
            return;
        }
        occurrence.setDerivation(null);
        occurrence.setRoutingIssue(null);
        routeDerivation(occurrence, null);
        occurrenceRepository.save(occurrence);
    }

    @Transactional(readOnly = true)
    public List<OccurrenceAssignmentResponse> assignmentHistory(Long actorId, String occurrenceId) {
        User actor = accessService.findActor(actorId);
        Occurrence occurrence = findOccurrence(occurrenceId);
        accessService.requireCanViewOccurrence(actor, occurrence);
        return assignmentRepository.findByOccurrence_OccurrenceIdOrderByAssignmentIdAsc(occurrenceId)
                .stream()
                .map(OccurrenceAssignmentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OccurrenceReferralResponse> referralHistory(Long actorId, String occurrenceId) {
        User actor = accessService.findActor(actorId);
        Occurrence occurrence = findOccurrence(occurrenceId);
        accessService.requireCanViewOccurrence(actor, occurrence);
        return referralRepository.findByOccurrence_OccurrenceIdOrderByReferralIdAsc(occurrenceId)
                .stream()
                .map(OccurrenceReferralResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StatusHistoryResponse> statusHistory(Long actorId, String occurrenceId) {
        User actor = accessService.findActor(actorId);
        Occurrence occurrence = findOccurrence(occurrenceId);
        accessService.requireCanViewOccurrence(actor, occurrence);
        return statusHistoryRepository.findByOccurrence_OccurrenceIdOrderByStatusHistoryIdAsc(occurrenceId)
                .stream()
                .map(StatusHistoryResponse::from)
                .toList();
    }

    @Transactional
    public void deleteHistory(String occurrenceId) {
        referralRepository.deleteByOccurrence_OccurrenceId(occurrenceId);
        assignmentRepository.deleteByOccurrence_OccurrenceId(occurrenceId);
        statusHistoryRepository.deleteByOccurrence_OccurrenceId(occurrenceId);
    }

    private void ensureAwaitingDistribution(Occurrence occurrence) {
        if (occurrence.getResponsibleEntity() != null) {
            throw new ConflictException("A ocorrência já tem entidade responsável");
        }
        if (assignmentRepository.findFirstByOccurrence_OccurrenceIdAndStatusOrderByAssignmentIdDesc(
                occurrence.getOccurrenceId(), AssignmentStatus.PENDING).isPresent()) {
            throw new ConflictException("Existe uma atribuição pendente de resposta");
        }
    }

    private void assignEntity(Occurrence occurrence, ResponsibleEntity entity, User assignedBy) {
        LocalDateTime now = LocalDateTime.now();
        occurrence.setResponsibleEntity(entity);
        occurrence.setDerivation(null);
        occurrence.setRoutingIssue(null);
        occurrence.setLastUpdateDate(now);
        occurrenceRepository.save(occurrence);

        OccurrenceAssignment assignment = new OccurrenceAssignment();
        assignment.setOccurrence(occurrence);
        assignment.setResponsibleEntity(entity);
        assignment.setAssignedBy(assignedBy);
        assignment.setAssignedAt(now);
        assignment.setStatus(AssignmentStatus.PENDING);
        assignmentRepository.save(assignment);
    }

    private void cancelAcceptedAssignment(Occurrence occurrence) {
        assignmentRepository
                .findFirstByOccurrence_OccurrenceIdAndStatusOrderByAssignmentIdDesc(
                        occurrence.getOccurrenceId(), AssignmentStatus.ACCEPTED)
                .ifPresent(accepted -> {
                    accepted.setStatus(AssignmentStatus.CANCELLED);
                    assignmentRepository.save(accepted);
                });
    }

    private void routeDerivation(Occurrence occurrence, Derivation requestedDerivation) {
        ResponsibleEntity entity = occurrence.getResponsibleEntity();
        if (requestedDerivation != null && requestedDerivation.isActive()
                && requestedDerivation.getResponsibleEntity().getResponsibleId()
                        .equals(entity.getResponsibleId())) {
            occurrence.setDerivation(requestedDerivation);
            occurrence.setRoutingIssue(null);
            return;
        }
        OccurrenceEligibilityService.DerivationRoute route = eligibilityService
                .chooseDerivation(entity, occurrence);
        occurrence.setDerivation(route.derivation());
        occurrence.setRoutingIssue(route.issue());
    }

    private void saveReferral(Occurrence occurrence,
            ResponsibleEntity fromEntity, Derivation fromDerivation,
            ResponsibleEntity toEntity, Derivation toDerivation,
            String reason, String description, User actor, LocalDateTime now) {
        OccurrenceReferral referral = new OccurrenceReferral();
        referral.setOccurrence(occurrence);
        referral.setFromEntity(fromEntity);
        referral.setFromDerivation(fromDerivation);
        referral.setToEntity(toEntity);
        referral.setToDerivation(toDerivation);
        referral.setReason(reason);
        referral.setDescription(description);
        referral.setReferredBy(actor);
        referral.setReferredAt(now);
        referralRepository.save(referral);
    }

    private Derivation findDerivation(Long derivationId) {
        return derivationRepository.findById(derivationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Derivação não encontrada: " + derivationId));
    }

    private Occurrence findOccurrence(String occurrenceId) {
        return occurrenceRepository.findById(occurrenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Ocorrência não encontrada: " + occurrenceId));
    }

    private static String requiredText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException("O campo '" + field + "' é obrigatório");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(
                    "O campo '" + field + "' deve ter no máximo " + maxLength + " caracteres");
        }
        return trimmed;
    }

    private static String optionalText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(
                    "O campo '" + field + "' deve ter no máximo " + maxLength + " caracteres");
        }
        return trimmed;
    }
}
