package mz.co.zelaurbana.dto;

import java.time.LocalDateTime;

import mz.co.zelaurbana.entity.StatusHistory;

public record StatusHistoryResponse(
        Long id,
        String lastStatus,
        String newStatus,
        String reason,
        LocalDateTime changeDate,
        Long changedById,
        String changedByName) {

    public static StatusHistoryResponse from(StatusHistory history) {
        return new StatusHistoryResponse(
                history.getStatusHistoryId(),
                history.getLastStatus(),
                history.getNewStatus(),
                history.getReason(),
                history.getChangeDate(),
                history.getChangedBy() == null ? null : history.getChangedBy().getUserId(),
                history.getChangedBy() == null ? null : history.getChangedBy().fullName());
    }
}
