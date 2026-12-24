package mz.co.zelaurbana.dto;

public record CreateUserRequest(
        String name,
        String lastname,
        String email,
        String contact,
        String password,
        Long roleId,
        Long responsibleId,
        Boolean active) {
}
