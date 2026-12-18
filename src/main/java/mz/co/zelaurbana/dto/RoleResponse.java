package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.Role;

public record RoleResponse(Long id, String name, String description) {

    public static RoleResponse from(Role role) {
        return new RoleResponse(role.getRoleId(), role.getName(), role.getDescription());
    }
}
