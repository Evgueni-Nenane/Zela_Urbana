package mz.co.zelaurbana.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.dto.ChangePasswordRequest;
import mz.co.zelaurbana.dto.CreateUserRequest;
import mz.co.zelaurbana.dto.RegisterRequest;
import mz.co.zelaurbana.dto.UpdateUserRequest;
import mz.co.zelaurbana.dto.UserOrganizationRequest;
import mz.co.zelaurbana.entity.Derivation;
import mz.co.zelaurbana.entity.OperationalTeam;
import mz.co.zelaurbana.entity.Permission;
import mz.co.zelaurbana.entity.ResponsibleEntity;
import mz.co.zelaurbana.entity.Role;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ConflictException;
import mz.co.zelaurbana.exception.ForbiddenException;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.DerivationRepository;
import mz.co.zelaurbana.repository.OccurrenceAssignmentRepository;
import mz.co.zelaurbana.repository.OperationalTeamRepository;
import mz.co.zelaurbana.repository.ResponsibleEntityRepository;
import mz.co.zelaurbana.repository.RoleRepository;
import mz.co.zelaurbana.repository.SessionRepository;
import mz.co.zelaurbana.repository.StatusHistoryRepository;
import mz.co.zelaurbana.repository.TeamAssignmentRepository;
import mz.co.zelaurbana.repository.UserRepository;

@Service
public class UserService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final String ROLE_CITIZEN = "CIDADAO";
    private static final int PASSWORD_MIN_LENGTH = 8;
    private static final int PASSWORD_MAX_LENGTH = 72;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final ResponsibleEntityRepository responsibleEntityRepository;
    private final DerivationRepository derivationRepository;
    private final OperationalTeamRepository teamRepository;
    private final OccurrenceAssignmentRepository assignmentRepository;
    private final TeamAssignmentRepository teamAssignmentRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final SessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessService accessService;

    public UserService(UserRepository userRepository,
            RoleRepository roleRepository,
            ResponsibleEntityRepository responsibleEntityRepository,
            DerivationRepository derivationRepository,
            OperationalTeamRepository teamRepository,
            OccurrenceAssignmentRepository assignmentRepository,
            TeamAssignmentRepository teamAssignmentRepository,
            StatusHistoryRepository statusHistoryRepository,
            SessionRepository sessionRepository,
            PasswordEncoder passwordEncoder,
            AccessService accessService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.responsibleEntityRepository = responsibleEntityRepository;
        this.derivationRepository = derivationRepository;
        this.teamRepository = teamRepository;
        this.assignmentRepository = assignmentRepository;
        this.teamAssignmentRepository = teamAssignmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers(Long actorId) {
        User actor = accessService.findActor(actorId);
        if (accessService.hasPermission(actor, Permissions.MANAGE_USERS)) {
            return userRepository.findAll();
        }
        ResponsibleEntity entity = actor.getResponsibleEntity();
        if (entity != null && accessService.isEntityHead(actor, entity)) {
            return userRepository.findByResponsibleEntity_ResponsibleId(entity.getResponsibleId());
        }
        throw new ForbiddenException("Permissão insuficiente para consultar utilizadores");
    }

    @Transactional(readOnly = true)
    public User getUser(Long actorId, Long id) {
        User actor = accessService.findActor(actorId);
        User target = findUser(id);
        if (!accessService.hasPermission(actor, Permissions.MANAGE_USERS)
                && !actor.getUserId().equals(target.getUserId())
                && !(actor.getResponsibleEntity() != null && target.getResponsibleEntity() != null
                        && actor.getResponsibleEntity().getResponsibleId()
                                .equals(target.getResponsibleEntity().getResponsibleId())
                        && accessService.isEntityHead(actor, actor.getResponsibleEntity()))) {
            throw new ForbiddenException("Sem permissão para consultar este utilizador");
        }
        return target;
    }

    @Transactional
    public User createUser(Long actorId, CreateUserRequest request) {
        User actor = accessService.findActor(actorId);
        boolean globalManager = accessService.hasPermission(actor, Permissions.MANAGE_USERS);
        if (!globalManager && !isEntityHead(actor)) {
            throw new ForbiddenException("Permissão insuficiente para criar utilizadores");
        }
        if (request == null) {
            throw new BadRequestException("Dados do utilizador são obrigatórios");
        }

        String name = requiredText(request.name(), "name", 45);
        String lastname = requiredText(request.lastname(), "lastname", 45);
        String email = validEmail(request.email());
        String contact = requiredText(request.contact(), "contact", 10);
        String password = validPassword(request.password());

        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("E-mail já cadastrado");
        }

        Role role = findRole(request.roleId());
        ResponsibleEntity responsible = resolveResponsibleForActor(actor, globalManager, request.responsibleId());
        validateRoleAssignment(role, responsible, globalManager);

        OrganizationalPlacement placement = resolvePlacement(
                responsible, request.derivationId(), request.teamId());

        User user = new User();
        user.setName(name);
        user.setLastname(lastname);
        user.setEmail(email);
        user.setContact(contact);
        user.setPassword(passwordEncoder.encode(password));
        user.setActive(request.active() == null || request.active());
        user.setRegistrationDate(LocalDateTime.now());
        user.setRole(role);
        user.setResponsibleEntity(responsible);
        user.setDerivation(placement.derivation());
        user.setTeam(placement.team());
        return userRepository.save(user);
    }

    @Transactional
    public User registerCitizen(RegisterRequest request) {
        String name = requiredText(request.name(), "name", 45);
        String lastname = requiredText(request.lastname(), "lastname", 45);
        String email = validEmail(request.email());
        String contact = requiredText(request.contact(), "contact", 10);
        String password = validPassword(request.password());

        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("E-mail já cadastrado");
        }

        Role citizenRole = roleRepository.findByNameIgnoreCaseAndResponsibleEntityIsNull(ROLE_CITIZEN)
                .orElseThrow(() -> new BadRequestException(
                        "Perfil de cidadão (CIDADAO) não configurado na base de dados"));

        User user = new User();
        user.setName(name);
        user.setLastname(lastname);
        user.setEmail(email);
        user.setContact(contact);
        user.setPassword(passwordEncoder.encode(password));
        user.setActive(true);
        user.setRegistrationDate(LocalDateTime.now());
        user.setRole(citizenRole);
        user.setResponsibleEntity(null);
        user.setDerivation(null);
        user.setTeam(null);
        return userRepository.save(user);
    }

    @Transactional
    public User updateUser(Long actorId, Long id, UpdateUserRequest request) {
        User actor = accessService.findActor(actorId);
        User user = findUser(id);
        boolean globalManager = accessService.hasPermission(actor, Permissions.MANAGE_USERS);
        requireCanManageUser(actor, user, globalManager);
        if (request == null) {
            throw new BadRequestException("Dados do utilizador são obrigatórios");
        }

        if (request.name() != null) {
            user.setName(requiredText(request.name(), "name", 45));
        }
        if (request.lastname() != null) {
            user.setLastname(requiredText(request.lastname(), "lastname", 45));
        }
        if (request.contact() != null) {
            user.setContact(requiredText(request.contact(), "contact", 10));
        }
        if (request.email() != null) {
            String email = validEmail(request.email());
            if (!email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmail(email)) {
                throw new ConflictException("E-mail já cadastrado");
            }
            user.setEmail(email);
        }

        ResponsibleEntity responsible = user.getResponsibleEntity();
        if (request.responsibleId() != null) {
            if (!globalManager && !request.responsibleId().equals(responsible == null ? null : responsible.getResponsibleId())) {
                throw new ForbiddenException("O chefe só pode gerir utilizadores da sua entidade");
            }
            responsible = findResponsibleEntity(request.responsibleId());
        }

        if (request.roleId() != null) {
            Role role = findRole(request.roleId());
            validateRoleAssignment(role, responsible, globalManager);
            user.setRole(role);
        } else if (responsible != null && request.responsibleId() != null
                && !responsible.getResponsibleId().equals(user.getResponsibleEntity() == null
                        ? null : user.getResponsibleEntity().getResponsibleId())) {
            validateRoleAssignment(user.getRole(), responsible, globalManager);
        }

        if (request.responsibleId() != null && (user.getResponsibleEntity() == null
                || !user.getResponsibleEntity().getResponsibleId().equals(request.responsibleId()))) {
            ResponsibleEntity oldEntity = user.getResponsibleEntity();
            if (oldEntity != null && oldEntity.getHeadUser() != null
                    && oldEntity.getHeadUser().getUserId().equals(user.getUserId())) {
                throw new ConflictException("O chefe da entidade não pode ser transferido para outra entidade");
            }
            if (user.getTeam() != null) {
                User leader = user.getTeam().getLeader();
                if (leader != null && leader.getUserId().equals(user.getUserId())) {
                    user.getTeam().setLeader(null);
                    teamRepository.save(user.getTeam());
                }
            }
            user.setResponsibleEntity(responsible);
            user.setDerivation(null);
            user.setTeam(null);
        }

        if (request.active() != null) {
            user.setActive(request.active());
        }
        return userRepository.save(user);
    }

    @Transactional
    public User updateOrganization(Long actorId, Long id, UserOrganizationRequest request) {
        User actor = accessService.findActor(actorId);
        User user = findUser(id);
        boolean globalManager = accessService.hasPermission(actor, Permissions.MANAGE_USERS);
        requireCanManageUser(actor, user, globalManager);
        if (request == null) {
            throw new BadRequestException("Dados de colocação organizacional são obrigatórios");
        }

        OrganizationalPlacement placement = resolvePlacement(
                user.getResponsibleEntity(), request.derivationId(), request.teamId());

        if (user.getTeam() != null && (placement.team() == null
                || !user.getTeam().getTeamId().equals(placement.team().getTeamId()))) {
            User leader = user.getTeam().getLeader();
            if (leader != null && leader.getUserId().equals(user.getUserId())) {
                user.getTeam().setLeader(null);
                teamRepository.save(user.getTeam());
            }
        }

        user.setDerivation(placement.derivation());
        user.setTeam(placement.team());
        return userRepository.save(user);
    }

    @Transactional
    public void changePassword(Long id, ChangePasswordRequest request) {
        User user = findUser(id);
        if (request == null) {
            throw new BadRequestException("Nova password obrigatória");
        }
        String newPassword = validPassword(request.newPassword());
        user.setPassword(passwordEncoder.encode(newPassword));
    }

    @Transactional
    public void changePasswordAs(Long actorId, Long id, ChangePasswordRequest request) {
        User actor = accessService.findActor(actorId);
        if (!actor.getUserId().equals(id) && !accessService.hasPermission(actor, Permissions.MANAGE_USERS)) {
            throw new ForbiddenException("Sem permissão para alterar a password deste utilizador");
        }
        changePassword(id, request);
    }

    @Transactional
    public void deleteUser(Long actorId, Long id) {
        User actor = accessService.findActor(actorId);
        User user = findUser(id);
        if (!accessService.hasPermission(actor, Permissions.MANAGE_USERS)) {
            if (!isEntityHead(actor) || user.getResponsibleEntity() == null
                    || !actor.getResponsibleEntity().getResponsibleId()
                            .equals(user.getResponsibleEntity().getResponsibleId())) {
                throw new ForbiddenException("Sem permissão para remover este utilizador");
            }
        }
        ResponsibleEntity entity = user.getResponsibleEntity();
        if (entity != null && entity.getHeadUser() != null
                && entity.getHeadUser().getUserId().equals(user.getUserId())) {
            throw new ConflictException("O chefe da entidade não pode ser removido");
        }
        if (assignmentRepository.existsByAssignedBy_UserId(id)
                || assignmentRepository.existsByRespondedBy_UserId(id)
                || teamAssignmentRepository.existsByAssignedBy_UserId(id)
                || statusHistoryRepository.existsByChangedBy_UserId(id)) {
            throw new ConflictException("O utilizador possui histórico institucional e não pode ser removido");
        }
        teamRepository.findByLeader_UserId(id).ifPresent(team -> {
            team.setLeader(null);
            teamRepository.save(team);
        });
        sessionRepository.deleteByUser(user);
        userRepository.delete(user);
    }

    @Transactional(readOnly = true)
    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Utilizador não encontrado"));
    }

    private void requireCanManageUser(User actor, User target, boolean globalManager) {
        if (globalManager) {
            return;
        }
        ResponsibleEntity entity = actor.getResponsibleEntity();
        if (entity == null || !accessService.isEntityHead(actor, entity)) {
            throw new ForbiddenException("Permissão insuficiente para gerir utilizadores");
        }
        if (target.getResponsibleEntity() == null
                || !target.getResponsibleEntity().getResponsibleId().equals(entity.getResponsibleId())) {
            throw new ForbiddenException("O chefe só pode gerir utilizadores da sua entidade");
        }
    }

    private boolean isEntityHead(User actor) {
        ResponsibleEntity entity = actor.getResponsibleEntity();
        return entity != null && accessService.isEntityHead(actor, entity);
    }

    private ResponsibleEntity resolveResponsibleForActor(User actor, boolean globalManager, Long responsibleId) {
        if (globalManager) {
            return responsibleId == null ? null : findResponsibleEntity(responsibleId);
        }
        ResponsibleEntity ownEntity = actor.getResponsibleEntity();
        if (responsibleId != null && !responsibleId.equals(ownEntity.getResponsibleId())) {
            throw new ForbiddenException("O chefe só pode criar utilizadores na sua entidade");
        }
        return ownEntity;
    }

    private void validateRoleAssignment(Role role, ResponsibleEntity responsible, boolean globalManager) {
        if (!globalManager) {
            if (role.isSystemRole() || role.getResponsibleEntity() == null) {
                throw new ForbiddenException(
                        "O chefe de entidade só pode atribuir roles criadas para a própria entidade");
            }
            if (responsible == null || !role.getResponsibleEntity().getResponsibleId()
                    .equals(responsible.getResponsibleId())) {
                throw new BadRequestException("A role pertence a outra entidade");
            }
            return;
        }
        if (responsible != null && role.isSystemRole()) {
            throw new BadRequestException("Roles de sistema não podem ter vínculo organizacional");
        }
        if (role.getResponsibleEntity() != null) {
            if (responsible == null || !role.getResponsibleEntity().getResponsibleId()
                    .equals(responsible.getResponsibleId())) {
                throw new BadRequestException("A role pertence a outra entidade");
            }
        }
    }

    private OrganizationalPlacement resolvePlacement(ResponsibleEntity responsible,
            Long derivationId, Long teamId) {
        OperationalTeam team = teamId == null ? null : teamRepository.findById(teamId)
                .orElseThrow(() -> new BadRequestException("Equipa não encontrada: " + teamId));
        Derivation derivation = derivationId == null ? null : derivationRepository.findById(derivationId)
                .orElseThrow(() -> new BadRequestException("Derivação não encontrada: " + derivationId));

        if (team != null) {
            if (responsible == null) {
                throw new BadRequestException("Uma equipa exige que o utilizador pertença a uma entidade");
            }
            if (!team.getDerivation().getResponsibleEntity().getResponsibleId()
                    .equals(responsible.getResponsibleId())) {
                throw new BadRequestException("A equipa não pertence à entidade do utilizador");
            }
            if (derivation != null && !derivation.getDerivationId()
                    .equals(team.getDerivation().getDerivationId())) {
                throw new BadRequestException("A equipa não pertence à derivação indicada");
            }
            derivation = team.getDerivation();
        }

        if (derivation != null) {
            if (responsible == null) {
                throw new BadRequestException("Uma derivação exige que o utilizador pertença a uma entidade");
            }
            if (!derivation.getResponsibleEntity().getResponsibleId()
                    .equals(responsible.getResponsibleId())) {
                throw new BadRequestException("A derivação não pertence à entidade do utilizador");
            }
        }
        return new OrganizationalPlacement(derivation, team);
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilizador não encontrado: " + id));
    }

    private Role findRole(Long roleId) {
        if (roleId == null) {
            throw new BadRequestException("O campo 'roleId' é obrigatório");
        }
        return roleRepository.findWithPermissionsByRoleId(roleId)
                .orElseThrow(() -> new BadRequestException("Role não encontrada: " + roleId));
    }

    private ResponsibleEntity findResponsibleEntity(Long responsibleId) {
        return responsibleEntityRepository.findById(responsibleId)
                .orElseThrow(() -> new BadRequestException(
                        "Entidade responsável não encontrada: " + responsibleId));
    }

    private static String validPassword(String value) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException("O campo 'password' é obrigatório");
        }
        if (value.length() > PASSWORD_MAX_LENGTH) {
            throw new BadRequestException(
                    "O campo 'password' deve ter no máximo " + PASSWORD_MAX_LENGTH + " caracteres");
        }
        if (value.length() < PASSWORD_MIN_LENGTH) {
            throw new BadRequestException(
                    "O campo 'password' deve ter pelo menos " + PASSWORD_MIN_LENGTH + " caracteres");
        }
        return value;
    }

    private static String validEmail(String value) {
        String email = requiredText(value, "email", 45).toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new BadRequestException("E-mail inválido");
        }
        return email;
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

    private record OrganizationalPlacement(Derivation derivation, OperationalTeam team) {
    }
}
