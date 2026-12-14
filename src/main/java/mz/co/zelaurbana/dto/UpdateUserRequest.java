package mz.co.zelaurbana.dto;

/**
 * Atualização parcial: campos nulos são ignorados. A password não é alterada
 * por este endpoint.
 */
public record UpdateUserRequest(
        String name,
        String lastname,
        String email,
        String contact,
        Long roleId,
        Long responsibleId,
        Boolean active) {
}
