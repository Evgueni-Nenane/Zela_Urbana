package mz.co.zelaurbana.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.dto.EligibleEntityResponse;
import mz.co.zelaurbana.dto.OccurrenceAssignmentResponse;
import mz.co.zelaurbana.dto.RespondAssignmentRequest;
import mz.co.zelaurbana.dto.SelectEntityRequest;
import mz.co.zelaurbana.dto.SelectTeamRequest;
import mz.co.zelaurbana.dto.StatusHistoryResponse;
import mz.co.zelaurbana.dto.TeamAssignmentResponse;
import mz.co.zelaurbana.dto.UpdateOccurrenceStatusRequest;
import mz.co.zelaurbana.entity.AssignmentStatus;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.OccurrenceAssignment;
import mz.co.zelaurbana.entity.OccurrenceStatus;
import mz.co.zelaurbana.entity.OperationalTeam;
import mz.co.zelaurbana.entity.ResponsibleEntity;
import mz.co.zelaurbana.entity.StatusHistory;
import mz.co.zelaurbana.entity.TeamAssignment;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ConflictException;
import mz.co.zelaurbana.exception.ForbiddenException;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.OccurrenceAssignmentRepository;
import mz.co.zelaurbana.repository.OccurrenceRepository;
import mz.co.zelaurbana.repository.OperationalTeamRepository;
import mz.co.zelaurbana.repository.ResponsibleEntityRepository;
import mz.co.zelaurbana.repository.StatusHistoryRepository;
import mz.co.zelaurbana.repository.TeamAssignmentRepository;

/**
 * Distribuição institucional, resposta das entidades, encaminhamento para
 * derivações, triagem de equipas e histórico de estados.
 */
@Service
public class OccurrenceAssignmentService {

    private static final int REFUSAL_DETAILS_MAX_LENGTH = 1000;
    private static final int STATUS_REASON_MAX_LENGTH = 255;
    private static final String DEFAULT_STATUS_REASON = "Actualização de estado";

    private final OccurrenceRepository occurrenceRepository;
    private final OccurrenceAssignmentRepository assignmentRepository;
    private final TeamAssignmentRepository teamAssignmentRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final OperationalTeamRepository teamRepository;
    private final ResponsibleEntityRepository responsibleEntityRepository;
    private final OccurrenceEligibilityService eligibilityService;
    private final AccessService accessService;

    public OccurrenceAssignmentService(OccurrenceRepository occurrenceRepository,
            OccurrenceAssignmentRepository assignmentRepository,
            TeamAssignmentRepository teamAssignmentRepository,
            StatusHistoryRepository statusHistoryRepository,
            OperationalTeamRepository teamRepository,
            ResponsibleEntityRepository responsibleEntityRepository,
            OccurrenceEligibilityService eligibilityService,
            AccessService accessService) {
        this.occurrenceRepository = occurrenceRepository;
        this.assignmentRepository = assignmentRepository;
        this.teamAssignmentRepository = teamAssignmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.teamRepository = teamRepository;
        this.responsibleEntityRepository = responsibleEntityRepository;
        this.eligibilityService = eligibilityService;
        this.accessService = accessService;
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
        return assignmentRepository.existsByOccurrence_OccurrenceIdAndStatus(
                occurrenceId, AssignmentStatus.ACCEPTED);
    }

    @Transactional
    public Occurrence redistribute(Long actorId, String occurrenceId) {
        accessService.requirePermission(actorId, Permissions.DISTRIBUTE_OCCURRENCE);
        Occurrence occurrence = findOccurrence(occurrenceId);
        ensureAwaitingDistribution(occurrence);
        autoDistribute(occurrence);
        return occurrence;
    }

    @Transactional(readOnly = true)
    public List<EligibleEntityResponse> eligibleEntities(Long actorId, String occurrenceId) {
        accessService.requirePermission(actorId, Permissions.DISTRIBUTE_OCCURRENCE);
        Occurrence occurrence = findOccurrence(occurrenceId);
        Set<Long> refused = eligibilityService.refusedEntityIds(occurrence);
        return eligibilityService.eligibleEntities(occurrence).stream()
                .map(entity -> new EligibleEntityResponse(
                        entity.getResponsibleId(),
                        entity.getName(),
                        refused.contains(entity.getResponsibleId())))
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

            routeDerivation(occurrence);
            occurrence.setLastUpdateDate(now);
            occurrenceRepository.save(occurrence);
            return occurrence;
        }

        if (request.reason() == null) {
            throw new BadRequestException("O motivo da recusa é obrigatório");
        }
        String details = requiredText(request.details(), "details", REFUSAL_DETAILS_MAX_LENGTH);
        assignment.setStatus(AssignmentStatus.REFUSED);
        assignment.setRefusalReason(request.reason());
        assignment.setRefusalDetails(details);
        assignmentRepository.save(assignment);

        occurrence.setResponsibleEntity(null);
        occurrence.setDerivation(null);
        occurrence.setTeam(null);
        occurrence.setRoutingIssue(null);
        occurrence.setLastUpdateDate(now);
        autoDistribute(occurrence);
        occurrenceRepository.save(occurrence);
        return occurrence;
    }

    @Transactional
    public Occurrence selectTeam(Long actorId, String occurrenceId, SelectTeamRequest request) {
        User actor = accessService.requirePermission(actorId, Permissions.TRIAGE_OCCURRENCE);
        Occurrence occurrence = findOccurrence(occurrenceId);
        if (actor.getDerivation() == null) {
            throw new ForbiddenException("O utilizador não pertence a nenhuma derivação");
        }
        if (occurrence.getDerivation() == null) {
            throw new BadRequestException("A ocorrência não tem derivação atribuída para triagem");
        }
        if (!occurrence.getDerivation().getDerivationId()
                .equals(actor.getDerivation().getDerivationId())) {
            throw new ForbiddenException("Apenas o gestor da derivação responsável pode fazer a triagem");
        }
        if (request == null || request.teamId() == null) {
            throw new BadRequestException("O campo 'teamId' é obrigatório");
        }
        OperationalTeam team = teamRepository.findById(request.teamId())
                .orElseThrow(() -> new ResourceNotFoundException("Equipa não encontrada: " + request.teamId()));
        if (!team.getDerivation().getDerivationId()
                .equals(occurrence.getDerivation().getDerivationId())) {
            throw new BadRequestException("A equipa seleccionada não pertence à derivação responsável");
        }
        if (occurrence.getTeam() != null
                && occurrence.getTeam().getTeamId().equals(team.getTeamId())) {
            throw new ConflictException("A ocorrência já está atribuída a esta equipa");
        }

        LocalDateTime now = LocalDateTime.now();
        occurrence.setTeam(team);
        occurrence.setLastUpdateDate(now);
        occurrenceRepository.save(occurrence);

        TeamAssignment assignment = new TeamAssignment();
        assignment.setOccurrence(occurrence);
        assignment.setTeam(team);
        assignment.setAssignedBy(actor);
        assignment.setAssignedAt(now);
        teamAssignmentRepository.save(assignment);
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
        boolean teamLeader = accessService.hasPermission(actor, Permissions.UPDATE_OCCURRENCE_STATUS)
                && actor.getTeam() != null
                && occurrence.getTeam() != null
                && actor.getTeam().getTeamId().equals(occurrence.getTeam().getTeamId());
        if (!globalManager && !teamLeader) {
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
        return occurrenceRepository.save(occurrence);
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
        occurrence.setTeam(null);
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
                occurrence.setTeam(null);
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
        occurrence.setTeam(null);
        occurrence.setRoutingIssue(null);
        routeDerivation(occurrence);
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
    public List<TeamAssignmentResponse> teamAssignmentHistory(Long actorId, String occurrenceId) {
        User actor = accessService.findActor(actorId);
        Occurrence occurrence = findOccurrence(occurrenceId);
        accessService.requireCanViewOccurrence(actor, occurrence);
        return teamAssignmentRepository.findByOccurrence_OccurrenceIdOrderByTeamAssignmentIdAsc(occurrenceId)
                .stream()
                .map(TeamAssignmentResponse::from)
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
        teamAssignmentRepository.deleteByOccurrence_OccurrenceId(occurrenceId);
        assignmentRepository.deleteByOccurrence_OccurrenceId(occurrenceId);
        statusHistoryRepository.deleteByOccurrence_OccurrenceId(occurrenceId);
    }

    private void ensureAwaitingDistribution(Occurrence occurrence) {
        if (assignmentRepository.existsByOccurrence_OccurrenceIdAndStatus(
                occurrence.getOccurrenceId(), AssignmentStatus.ACCEPTED)) {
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
        occurrence.setTeam(null);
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

    private void routeDerivation(Occurrence occurrence) {
        OccurrenceEligibilityService.DerivationRoute route = eligibilityService
                .chooseDerivation(occurrence.getResponsibleEntity(), occurrence);
        occurrence.setDerivation(route.derivation());
        occurrence.setTeam(null);
        occurrence.setRoutingIssue(route.issue());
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
}
