package mz.co.zelaurbana.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.dto.PermissionResponse;
import mz.co.zelaurbana.dto.RoleRequest;
import mz.co.zelaurbana.dto.RoleResponse;
import mz.co.zelaurbana.entity.AuditAction;
import mz.co.zelaurbana.entity.Permission;
import mz.co.zelaurbana.entity.ResponsibleEntity;
import mz.co.zelaurbana.entity.Role;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ConflictException;
import mz.co.zelaurbana.exception.ForbiddenException;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.PermissionRepository;
import mz.co.zelaurbana.repository.ResponsibleEntityRepository;
import mz.co.zelaurbana.repository.RoleRepository;
import mz.co.zelaurbana.repository.UserRepository;

@Service
public class RoleService {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final ResponsibleEntityRepository responsibleEntityRepository;
    private final UserRepository userRepository;
    private final AccessService accessService;
    private final AuditService auditService;

    public RoleService(RoleRepository roleRepository,
            PermissionRepository permissionRepository,
            ResponsibleEntityRepository responsibleEntityRepository,
            UserRepository userRepository,
            AccessService accessService,
            AuditService auditService) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.responsibleEntityRepository = responsibleEntityRepository;
        this.userRepository = userRepository;
        this.accessService = accessService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<PermissionResponse> listPermissions(Long actorId) {
        User actor = accessService.findActor(actorId);
        if (accessService.hasAnyPermission(actor, Permissions.MANAGE_GLOBAL_ROLES, Permissions.MANAGE_USERS)) {
            return permissionRepository.findAll().stream()
                    .map(PermissionResponse::from)
                    .sorted((a, b) -> a.name().compareTo(b.name()))
                    .toList();
        }
        if (!accessService.isOwnEntityHead(actor)) {
            throw new ForbiddenException("Sem permissão para consultar o catálogo de permissões");
        }
        return permissionRepository.findAll().stream()
                .filter(Permission::isEntityAssignable)
                .map(PermissionResponse::from)
                .sorted((a, b) -> a.name().compareTo(b.name()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RoleResponse> listRoles(Long actorId) {
        User actor = accessService.findActor(actorId);
        if (accessService.hasPermission(actor, Permissions.MANAGE_GLOBAL_ROLES)) {
            return roleRepository.findAll().stream().map(RoleResponse::from).toList();
        }

        ResponsibleEntity entity = actor.getResponsibleEntity();
        if (entity == null || !accessService.isEntityHead(actor, entity)) {
            throw new ForbiddenException("Sem permissão para consultar roles");
        }

        return roleRepository.findAll().stream()
                .filter(role -> role.getResponsibleEntity() == null
                        || role.getResponsibleEntity().getResponsibleId()
                                .equals(entity.getResponsibleId()))
                .map(RoleResponse::from)
                .toList();
    }

    @Transactional
    public RoleResponse createGlobalRole(Long actorId, RoleRequest request) {
        User actor = accessService.requirePermission(actorId, Permissions.MANAGE_GLOBAL_ROLES);
        Role role = new Role();
        applyRoleFields(role, request, null, true);
        Role saved = roleRepository.save(role);
        auditService.record(actor, AuditAction.ROLE_CREATED, "Role: " + saved.getRoleId(),
                "Criado perfil global " + saved.getName());
        return RoleResponse.from(saved);
    }

    @Transactional
    public RoleResponse createEntityRole(Long actorId, Long entityId, RoleRequest request) {
        User actor = accessService.findActor(actorId);
        ResponsibleEntity entity = findEntity(entityId);
        accessService.requireEntityHead(actor, entity);

        Role role = new Role();
        role.setResponsibleEntity(entity);
        applyRoleFields(role, request, entity, false);
        Role saved = roleRepository.save(role);
        auditService.record(actor, AuditAction.ROLE_CREATED, "Role: " + saved.getRoleId(),
                "Criado perfil " + saved.getName() + " na entidade " + entity.getName());
        return RoleResponse.from(saved);
    }

    @Transactional
    public RoleResponse updateRole(Long actorId, Long roleId, RoleRequest request) {
        User actor = accessService.findActor(actorId);
        Role role = findRole(roleId);
        requireCanManageRole(actor, role);
        if (role.isSystemRole()) {
            throw new ConflictException("Roles de sistema não podem ser alteradas");
        }
        if (request == null) {
            throw new BadRequestException("Dados da role são obrigatórios");
        }

        String name = role.getName();
        if (request.name() != null) {
            name = requiredText(request.name(), "name", 45);
        }
        ensureUniqueName(name, role.getResponsibleEntity(), role.getRoleId());

        if (request.description() != null) {
            role.setDescription(requiredText(request.description(), "description", 255));
        }
        role.setName(name);
        if (request.permissionIds() != null) {
            role.setPermissions(resolvePermissions(request.permissionIds(), role.getResponsibleEntity() != null));
        }
        Role saved = roleRepository.save(role);
        auditService.record(actor, AuditAction.ROLE_UPDATED, "Role: " + saved.getRoleId(),
                "Actualizado perfil " + saved.getName());
        return RoleResponse.from(saved);
    }

    @Transactional
    public void deleteRole(Long actorId, Long roleId) {
        User actor = accessService.findActor(actorId);
        Role role = findRole(roleId);
        requireCanManageRole(actor, role);
        if (role.isSystemRole()) {
            throw new ConflictException("Roles de sistema não podem ser removidas");
        }
        if (userRepository.countByRole_RoleId(roleId) > 0) {
            throw new ConflictException("Role em uso por utilizadores");
        }
        roleRepository.delete(role);
        auditService.record(actor, AuditAction.ROLE_DELETED, "Role: " + roleId,
                "Removido perfil " + role.getName());
    }

    private void applyRoleFields(Role role, RoleRequest request, ResponsibleEntity entity, boolean global) {
        if (request == null) {
            throw new BadRequestException("Dados da role são obrigatórios");
        }
        String name = requiredText(request.name(), "name", 45);
        ensureUniqueName(name, entity, null);
        role.setName(name);
        role.setDescription(requiredText(request.description(), "description", 255));
        role.setResponsibleEntity(entity);
        role.setSystemRole(false);
        role.setPermissions(resolvePermissions(request.permissionIds(), !global));
    }

    private void requireCanManageRole(User actor, Role role) {
        if (role.getResponsibleEntity() == null) {
            if (!accessService.hasPermission(actor, Permissions.MANAGE_GLOBAL_ROLES)) {
                throw new ForbiddenException("Permissão insuficiente para gerir roles globais");
            }
            return;
        }
        accessService.requireEntityHead(actor, role.getResponsibleEntity());
    }

    private java.util.Set<Permission> resolvePermissions(List<Long> permissionIds, boolean entityScoped) {
        if (permissionIds == null || permissionIds.isEmpty()) {
            return new java.util.HashSet<>();
        }
        if (entityScoped) {
            for (Long permissionId : permissionIds) {
                if (permissionRepository.findById(permissionId)
                        .filter(permission -> !permission.isEntityAssignable()).isPresent()) {
                    throw new BadRequestException(
                            "Existem permissões que não podem ser atribuídas a roles de entidade");
                }
            }
        }
        List<Permission> found = permissionRepository.findAllById(new java.util.HashSet<>(permissionIds));
        if (found.size() != new java.util.HashSet<>(permissionIds).size()) {
            throw new BadRequestException("Existem permissões inexistentes no pedido");
        }
        if (entityScoped) {
            for (Permission permission : found) {
                if (!permission.isEntityAssignable()) {
                    throw new BadRequestException(
                            "A permissão '" + permission.getName() + "' não pode ser atribuída a roles de entidade");
                }
            }
        }
        return new java.util.HashSet<>(found);
    }

    private void ensureUniqueName(String name, ResponsibleEntity entity, Long ignoreRoleId) {
        String normalized = name.trim().toUpperCase(java.util.Locale.ROOT);
        for (Role existing : roleRepository.findAll()) {
            if (ignoreRoleId != null && ignoreRoleId.equals(existing.getRoleId())) {
                continue;
            }
            boolean sameScope = entity == null
                    ? existing.getResponsibleEntity() == null
                    : existing.getResponsibleEntity() != null
                            && existing.getResponsibleEntity().getResponsibleId()
                                    .equals(entity.getResponsibleId());
            if (sameScope && existing.getName().trim().toUpperCase(java.util.Locale.ROOT).equals(normalized)) {
                throw new ConflictException("Já existe uma role com o nome '" + name + "' neste âmbito");
            }
        }
    }

    private Role findRole(Long roleId) {
        return roleRepository.findWithPermissionsByRoleId(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role não encontrada: " + roleId));
    }

    private ResponsibleEntity findEntity(Long entityId) {
        return responsibleEntityRepository.findById(entityId)
                .orElseThrow(() -> new ResourceNotFoundException("Entidade responsável não encontrada: " + entityId));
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
