package mz.co.zelaurbana.dto;

import java.util.List;

import mz.co.zelaurbana.entity.Role;

public record RoleResponse(
        Long id,
        String name,
        String description,
        Long entityId,
        String entityName,
        boolean systemRole,
        List<PermissionResponse> permissions) {

    public static RoleResponse from(Role role) {
        return new RoleResponse(
                role.getRoleId(),
                role.getName(),
                role.getDescription(),
                role.getResponsibleEntity() == null ? null : role.getResponsibleEntity().getResponsibleId(),
                role.getResponsibleEntity() == null ? null : role.getResponsibleEntity().getName(),
                role.isSystemRole(),
                role.getPermissions().stream()
                        .map(PermissionResponse::from)
                        .sorted((a, b) -> a.name().compareTo(b.name()))
                        .toList());
    }
}
