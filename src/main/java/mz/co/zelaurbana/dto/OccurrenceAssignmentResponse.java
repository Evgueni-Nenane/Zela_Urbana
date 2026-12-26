package mz.co.zelaurbana.dto;

import java.time.LocalDateTime;

import mz.co.zelaurbana.entity.OccurrenceAssignment;

public record OccurrenceAssignmentResponse(
        Long id,
        Long responsibleEntityId,
        String responsibleEntityName,
        Long assignedById,
        String assignedByName,
        LocalDateTime assignedAt,
        String status,
        Long respondedById,
        String respondedByName,
        LocalDateTime respondedAt,
        String refusalReason,
        String refusalDetails) {

    public static OccurrenceAssignmentResponse from(OccurrenceAssignment assignment) {
        return new OccurrenceAssignmentResponse(
                assignment.getAssignmentId(),
                assignment.getResponsibleEntity().getResponsibleId(),
                assignment.getResponsibleEntity().getName(),
                assignment.getAssignedBy() == null ? null : assignment.getAssignedBy().getUserId(),
                assignment.getAssignedBy() == null ? null : assignment.getAssignedBy().fullName(),
                assignment.getAssignedAt(),
                assignment.getStatus().name(),
                assignment.getRespondedBy() == null ? null : assignment.getRespondedBy().getUserId(),
                assignment.getRespondedBy() == null ? null : assignment.getRespondedBy().fullName(),
                assignment.getRespondedAt(),
                assignment.getRefusalReason() == null ? null : assignment.getRefusalReason().name(),
                assignment.getRefusalDetails());
    }
}
