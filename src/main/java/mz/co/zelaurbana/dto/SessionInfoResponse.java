package mz.co.zelaurbana.dto;

public record SessionInfoResponse(
        Long id,
        String startedAt,
        String expiresAt,
        boolean current) {
}
