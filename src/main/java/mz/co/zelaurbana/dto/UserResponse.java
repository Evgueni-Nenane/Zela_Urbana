package mz.co.zelaurbana.dto;

import java.util.List;

import mz.co.zelaurbana.entity.Permission;
import mz.co.zelaurbana.entity.ResponsibleEntity;
import mz.co.zelaurbana.entity.Role;
import mz.co.zelaurbana.entity.User;

public record UserResponse(
        Long id,
        String name,
        String lastname,
        String email,
        String contact,
        String role,
        Long roleId,
        Long responsibleId,
        String responsibleName,
        Long derivationId,
        String derivationName,
        Long teamId,
        String teamName,
        boolean active,
        List<String> permissions) {

    public static UserResponse from(User user) {
        Role role = user.getRole();
        ResponsibleEntity responsible = user.getResponsibleEntity();
        List<String> permissions = role == null ? List.of()
                : role.getPermissions().stream()
                        .map(Permission::getName)
                        .sorted()
                        .toList();

        return new UserResponse(
                user.getUserId(),
                user.getName(),
                user.getLastname(),
                user.getEmail(),
                user.getContact(),
                role != null ? role.getName() : null,
                role != null ? role.getRoleId() : null,
                responsible != null ? responsible.getResponsibleId() : null,
                responsible != null ? responsible.getName() : null,
                user.getDerivation() != null ? user.getDerivation().getDerivationId() : null,
                user.getDerivation() != null ? user.getDerivation().getName() : null,
                user.getTeam() != null ? user.getTeam().getTeamId() : null,
                user.getTeam() != null ? user.getTeam().getName() : null,
                user.isActive(),
                permissions);
    }
}
