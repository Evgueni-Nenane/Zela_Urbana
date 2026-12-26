package mz.co.zelaurbana.dto;

import java.time.LocalDateTime;

import mz.co.zelaurbana.entity.TeamAssignment;

public record TeamAssignmentResponse(
        Long id,
        Long teamId,
        String teamName,
        Long derivationId,
        String derivationName,
        Long assignedById,
        String assignedByName,
        LocalDateTime assignedAt) {

    public static TeamAssignmentResponse from(TeamAssignment assignment) {
        return new TeamAssignmentResponse(
                assignment.getTeamAssignmentId(),
                assignment.getTeam().getTeamId(),
                assignment.getTeam().getName(),
                assignment.getTeam().getDerivation().getDerivationId(),
                assignment.getTeam().getDerivation().getName(),
                assignment.getAssignedBy().getUserId(),
                assignment.getAssignedBy().fullName(),
                assignment.getAssignedAt());
    }
}
