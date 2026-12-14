package mz.co.zelaurbana.dto;

public record LoginResponse(
        String token,
        String issuedAt,
        String expiresAt,
        UserResponse user) {
}
