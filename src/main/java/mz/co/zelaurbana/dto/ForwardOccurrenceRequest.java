package mz.co.zelaurbana.dto;

public record ForwardOccurrenceRequest(
        Long destinationDerivationId,
        Long destinationEntityId,
        String reason,
        String description) {
}
