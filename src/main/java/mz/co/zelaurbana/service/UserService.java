package mz.co.zelaurbana.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.dto.ChangePasswordRequest;
import mz.co.zelaurbana.dto.CreateUserRequest;
import mz.co.zelaurbana.dto.RegisterRequest;
import mz.co.zelaurbana.dto.UpdateUserRequest;
import mz.co.zelaurbana.entity.ResponsibleEntity;
import mz.co.zelaurbana.entity.Role;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ConflictException;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.ResponsibleEntityRepository;
import mz.co.zelaurbana.repository.RoleRepository;
import mz.co.zelaurbana.repository.SessionRepository;
import mz.co.zelaurbana.repository.UserRepository;

@Service
public class UserService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final String ROLE_CITIZEN = "CIDADAO";
    private static final String ROLE_OFFICER = "OFFICER";
    private static final int PASSWORD_MIN_LENGTH = 8;
    private static final int PASSWORD_MAX_LENGTH = 72;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final ResponsibleEntityRepository responsibleEntityRepository;
    private final SessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository,
            RoleRepository roleRepository,
            ResponsibleEntityRepository responsibleEntityRepository,
            SessionRepository sessionRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.responsibleEntityRepository = responsibleEntityRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    public User getUserById(Long id) {
        return findUser(id);
    }

    @Transactional(readOnly = true)
    public User getUserByEmail(String email) {return userRepository.findByEmail(email).get();}

    @Transactional
    public User createUser(CreateUserRequest request) {
        String name = requiredText(request.name(), "name", 45);
        String lastname = requiredText(request.lastname(), "lastname", 45);
        String email = validEmail(request.email());
        String contact = requiredText(request.contact(), "contact", 10);
        String password = validPassword(request.password());

        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("E-mail já cadastrado");
        }

        Role role = findRole(requiredId(request.roleId(), "roleId"));
        ResponsibleEntity responsible = resolveResponsibleEntity(role, request.responsibleId());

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

        return userRepository.save(user);
    }

    /**
     * Registo público de cidadão. O perfil é atribuído pelo servidor e a conta
     * fica sem entidade responsável.
     */
    @Transactional
    public User registerCitizen(RegisterRequest request) {
        String name = requiredText(request.name(), "name", 45);
        String lastname = requiredText(request.lastname(), "lastname", 45);
        String email = validEmail(request.email());
        String contact = requiredText(request.contact(), "contact", 9);
        String password = validPassword(request.password());

        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("E-mail já cadastrado");
        }

        Role citizenRole = roleRepository.findByNameIgnoreCase(ROLE_CITIZEN)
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

        return userRepository.save(user);
    }

    @Transactional
    public User updateUser(Long id, UpdateUserRequest request) {
        User user = findUser(id);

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
        if (request.roleId() != null) {
            user.setRole(findRole(request.roleId()));
        }
        if (request.responsibleId() != null) {
            user.setResponsibleEntity(findResponsibleEntity(request.responsibleId()));
        }
        if (request.active() != null) {
            user.setActive(request.active());
        }

        String roleName = normalizedRoleName(user.getRole());
        if (ROLE_CITIZEN.equals(roleName)) {
            user.setResponsibleEntity(null);
        } else if (ROLE_OFFICER.equals(roleName) && user.getResponsibleEntity() == null) {
            throw new BadRequestException(
                    "O campo 'responsibleId' é obrigatório para utilizadores de entidade");
        }

        return userRepository.save(user);
    }

    @Transactional
    public void changePassword(Long id, ChangePasswordRequest request) {
        User user = findUser(id);
        String newPassword = validPassword(request.newPassword());
        user.setPassword(passwordEncoder.encode(newPassword));
    }

    @Transactional
    public void deleteUser(Long id) {
        User user = findUser(id);
        sessionRepository.deleteByUser(user);
        userRepository.delete(user);
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilizador não encontrado: " + id));
    }

    private Role findRole(Long roleId) {
        return roleRepository.findById(roleId)
                .orElseThrow(() -> new BadRequestException("Role não encontrada: " + roleId));
    }

    private static String normalizedRoleName(Role role) {
        if (role == null || role.getName() == null) {
            return "";
        }
        return role.getName().trim().toUpperCase(Locale.ROOT);
    }

    private ResponsibleEntity resolveResponsibleEntity(Role role, Long responsibleId) {
        String roleName = normalizedRoleName(role);
        if (ROLE_CITIZEN.equals(roleName)) {
            return null;
        }
        if (responsibleId == null) {
            if (ROLE_OFFICER.equals(roleName)) {
                throw new BadRequestException(
                        "O campo 'responsibleId' é obrigatório para utilizadores de entidade");
            }
            return null;
        }
        return findResponsibleEntity(responsibleId);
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

    private static Long requiredId(Long value, String field) {
        if (value == null) {
            throw new BadRequestException("O campo '" + field + "' é obrigatório");
        }
        return value;
    }
}
