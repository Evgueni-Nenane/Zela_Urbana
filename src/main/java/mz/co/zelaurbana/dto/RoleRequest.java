package mz.co.zelaurbana.dto;

import java.util.List;

public record RoleRequest(
        String name,
        String description,
        List<Long> permissionIds) {
}
