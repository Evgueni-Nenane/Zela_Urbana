package mz.co.zelaurbana.dto;

public record EligibleEntityResponse(
        Long id,
        String name,
        boolean refused,
        String refusalReason,
        String refusalDetails) {
}
