package mz.co.zelaurbana.dto;

/**
 * Dados necessários para criar um utilizador. O e-mail é único e a password é
 * guardada com BCrypt.
 */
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
