package mz.co.zelaurbana.service;

import java.time.LocalDateTime;
import java.util.HashSet;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.entity.Permission;
import mz.co.zelaurbana.entity.Role;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.repository.PermissionRepository;
import mz.co.zelaurbana.repository.RoleRepository;
import mz.co.zelaurbana.repository.UserRepository;

/**
 * Garante o catálogo de permissões e o utilizador super administrador inicial.
 */
@Service
public class SeedService {

    public static final String SUPER_ADMIN_EMAIL = "admin@zelaurbana.mz";
    public static final String SUPER_ADMIN_PASSWORD = "Admin@12345";

    private final PermissionRepository permissionRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public SeedService(PermissionRepository permissionRepository,
            RoleRepository roleRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.permissionRepository = permissionRepository;
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void seed() {
        HashSet<Permission> allPermissions = new HashSet<>();
        for (Permissions.Definition definition : Permissions.ALL) {
            Permission permission = permissionRepository.findByName(definition.name())
                    .orElseGet(() -> new Permission(null, definition.name(), definition.description(),
                            definition.entityAssignable()));
            permission.setDescription(definition.description());
            permission.setEntityAssignable(definition.entityAssignable());
            allPermissions.add(permissionRepository.save(permission));
        }

        Role adminRole = roleRepository.findByNameIgnoreCaseAndResponsibleEntityIsNull("ADMIN")
                .orElseGet(Role::new);
        adminRole.setName("ADMIN");
        adminRole.setDescription("Super administrador com todas as permissões");
        adminRole.setSystemRole(true);
        adminRole.setResponsibleEntity(null);
        adminRole.setPermissions(allPermissions);
        adminRole = roleRepository.save(adminRole);

        Permission viewAll = permissionRepository.findByName(Permissions.VIEW_ALL_OCCURRENCES)
                .orElseThrow(() -> new IllegalStateException("Permissão VIEW_ALL_OCCURRENCES não semeada"));
        Role citizenRole = roleRepository.findByNameIgnoreCaseAndResponsibleEntityIsNull("CIDADAO")
                .orElseGet(Role::new);
        citizenRole.setName("CIDADAO");
        citizenRole.setDescription("Cidadão que reporta e acompanha ocorrências");
        citizenRole.setSystemRole(true);
        citizenRole.setResponsibleEntity(null);
        citizenRole.setPermissions(new HashSet<>(java.util.Set.of(viewAll)));
        roleRepository.save(citizenRole);

        if (!userRepository.existsByEmail(SUPER_ADMIN_EMAIL)) {
            User admin = new User();
            admin.setName("Super");
            admin.setLastname("Admin");
            admin.setEmail(SUPER_ADMIN_EMAIL);
            admin.setContact("840000000");
            admin.setPassword(passwordEncoder.encode(SUPER_ADMIN_PASSWORD));
            admin.setActive(true);
            admin.setRegistrationDate(LocalDateTime.now());
            admin.setRole(adminRole);
            admin.setResponsibleEntity(null);
            userRepository.save(admin);
        }
    }
}
