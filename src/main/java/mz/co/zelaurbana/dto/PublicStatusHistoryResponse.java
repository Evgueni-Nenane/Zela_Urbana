package mz.co.zelaurbana.dto;

import java.time.LocalDateTime;

import mz.co.zelaurbana.entity.StatusHistory;

public record PublicStatusHistoryResponse(
        Long id,
        String lastStatus,
        String newStatus,
        LocalDateTime changeDate) {

    public static PublicStatusHistoryResponse from(StatusHistory history) {
        return new PublicStatusHistoryResponse(
                history.getStatusHistoryId(),
                history.getLastStatus(),
                history.getNewStatus(),
                history.getChangeDate());
    }
}
