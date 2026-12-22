package mz.co.zelaurbana.dto;

public record RecoverVerifyRequest(
        String email,
        String code
) {
}
