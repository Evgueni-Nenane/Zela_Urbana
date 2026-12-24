package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.OccurrenceStatus;

/**
 * Atualização parcial: campos nulos são ignorados.
 */
public record UpdateOccurrenceRequest(
    String title,
    String description,
    String street,
    Long categoryId,
    Double latitude,
    Double longitude,
    OccurrenceStatus status
) {
}
