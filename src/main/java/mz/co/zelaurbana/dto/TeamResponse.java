package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.OperationalTeam;

public record TeamResponse(
        Long id,
        Long derivationId,
        String derivationName,
        String name,
        String description,
        Long leaderId,
        String leaderName) {

    public static TeamResponse from(OperationalTeam team) {
        return new TeamResponse(
                team.getTeamId(),
                team.getDerivation().getDerivationId(),
                team.getDerivation().getName(),
                team.getName(),
                team.getDescription(),
                team.getLeader() == null ? null : team.getLeader().getUserId(),
                team.getLeader() == null ? null : team.getLeader().fullName());
    }
}
