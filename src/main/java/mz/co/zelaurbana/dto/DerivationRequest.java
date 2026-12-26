package mz.co.zelaurbana.dto;

public record DerivationRequest(
        String name,
        String description,
        Long parentDerivationId) {
}
