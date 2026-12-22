package mz.co.zelaurbana.dto;

public record RecoverPasswordRequest(
        String email,
        String code,
        String newPassword
) {
}
