package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.OccurrenceStatus;

public record UpdateOccurrenceStatusRequest(
        OccurrenceStatus status,
        String reason) {
}
