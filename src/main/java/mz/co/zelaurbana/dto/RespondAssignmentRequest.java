package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.RefusalReason;

public record RespondAssignmentRequest(
        boolean accepted,
        RefusalReason reason,
        String details) {
}
