package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.Permission;

public record PermissionResponse(
        Long id,
        String name,
        String description,
        boolean entityAssignable) {

    public static PermissionResponse from(Permission permission) {
        return new PermissionResponse(
                permission.getPermissionId(),
                permission.getName(),
                permission.getDescription(),
                permission.isEntityAssignable());
    }
}
