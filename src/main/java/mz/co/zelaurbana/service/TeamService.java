package mz.co.zelaurbana.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.dto.TeamLeaderRequest;
import mz.co.zelaurbana.dto.TeamRequest;
import mz.co.zelaurbana.dto.TeamResponse;
import mz.co.zelaurbana.entity.Derivation;
import mz.co.zelaurbana.entity.OperationalTeam;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ConflictException;
import mz.co.zelaurbana.exception.ForbiddenException;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.DerivationRepository;
import mz.co.zelaurbana.repository.OccurrenceRepository;
import mz.co.zelaurbana.repository.OperationalTeamRepository;
import mz.co.zelaurbana.repository.TeamAssignmentRepository;
import mz.co.zelaurbana.repository.UserRepository;

@Service
public class TeamService {

    private final OperationalTeamRepository teamRepository;
    private final DerivationRepository derivationRepository;
    private final UserRepository userRepository;
    private final TeamAssignmentRepository teamAssignmentRepository;
    private final OccurrenceRepository occurrenceRepository;
    private final AccessService accessService;

    public TeamService(OperationalTeamRepository teamRepository,
            DerivationRepository derivationRepository,
            UserRepository userRepository,
            TeamAssignmentRepository teamAssignmentRepository,
            OccurrenceRepository occurrenceRepository,
            AccessService accessService) {
        this.teamRepository = teamRepository;
        this.derivationRepository = derivationRepository;
        this.userRepository = userRepository;
        this.teamAssignmentRepository = teamAssignmentRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> listByDerivation(Long actorId, Long derivationId) {
        User actor = accessService.findActor(actorId);
        Derivation derivation = findDerivation(derivationId);
        boolean canSee = accessService.hasPermission(actor, Permissions.MANAGE_ENTITIES)
                || (actor.getResponsibleEntity() != null
                        && actor.getResponsibleEntity().getResponsibleId()
                        .equals(derivation.getResponsibleEntity().getResponsibleId()));
        if (!canSee) {
            throw new ForbiddenException("Sem permissão para consultar as equipas desta derivação");
        }
        return teamRepository.findByDerivation_DerivationId(derivationId).stream()
                .map(TeamResponse::from)
                .toList();
    }

    @Transactional
    public TeamResponse create(Long actorId, Long derivationId, TeamRequest request) {
        User actor = accessService.findActor(actorId);
        Derivation derivation = findDerivation(derivationId);
        accessService.requireEntityHead(actor, derivation.getResponsibleEntity());
        if (request == null) {
            throw new BadRequestException("Dados da equipa são obrigatórios");
        }
        OperationalTeam team = new OperationalTeam();
        team.setDerivation(derivation);
        team.setName(requiredText(request.name(), "name", 150));
        team.setDescription(optionalText(request.description(), 255));
        return TeamResponse.from(teamRepository.save(team));
    }

    @Transactional
    public TeamResponse update(Long actorId, Long teamId, TeamRequest request) {
        User actor = accessService.findActor(actorId);
        OperationalTeam team = findTeam(teamId);
        accessService.requireEntityHead(actor, team.getDerivation().getResponsibleEntity());
        if (request == null) {
            throw new BadRequestException("Dados da equipa são obrigatórios");
        }
        if (request.name() != null) {
            team.setName(requiredText(request.name(), "name", 150));
        }
        if (request.description() != null) {
            team.setDescription(optionalText(request.description(), 255));
        }
        return TeamResponse.from(teamRepository.save(team));
    }

    @Transactional
    public void delete(Long actorId, Long teamId) {
        User actor = accessService.findActor(actorId);
        OperationalTeam team = findTeam(teamId);
        accessService.requireEntityHead(actor, team.getDerivation().getResponsibleEntity());
        if (userRepository.existsByTeam_TeamId(teamId)) {
            throw new ConflictException("A equipa possui utilizadores associados");
        }
        if (teamAssignmentRepository.existsByTeam_TeamId(teamId)
                || occurrenceRepository.existsByTeam_TeamId(teamId)) {
            throw new ConflictException("A equipa possui ocorrências atribuídas");
        }
        teamRepository.delete(team);
    }

    @Transactional
    public TeamResponse assignLeader(Long actorId, Long teamId, TeamLeaderRequest request) {
        User actor = accessService.findActor(actorId);
        OperationalTeam team = findTeam(teamId);
        accessService.requireEntityHead(actor, team.getDerivation().getResponsibleEntity());

        User leader = null;
        if (request != null && request.userId() != null) {
            leader = userRepository.findById(request.userId())
                    .orElseThrow(() -> new BadRequestException(
                            "Utilizador não encontrado: " + request.userId()));
            if (leader.getTeam() == null
                    || !leader.getTeam().getTeamId().equals(teamId)) {
                throw new BadRequestException(
                        "O chefe de equipa tem de pertencer à própria equipa");
            }
            if (!leader.isActive()) {
                throw new BadRequestException("O chefe de equipa tem de estar activo");
            }
            OperationalTeam currentlyLed = teamRepository.findByLeader_UserId(leader.getUserId()).orElse(null);
            if (currentlyLed != null && !currentlyLed.getTeamId().equals(teamId)) {
                throw new ConflictException("O utilizador já lidera outra equipa");
            }
        }
        team.setLeader(leader);
        return TeamResponse.from(teamRepository.save(team));
    }

    OperationalTeam findTeam(Long teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Equipa não encontrada: " + teamId));
    }

    private Derivation findDerivation(Long derivationId) {
        return derivationRepository.findById(derivationId)
                .orElseThrow(() -> new ResourceNotFoundException("Derivação não encontrada: " + derivationId));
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

    private static String optionalText(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(
                    "O campo 'description' deve ter no máximo " + maxLength + " caracteres");
        }
        return trimmed;
    }
}
