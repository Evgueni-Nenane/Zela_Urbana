package mz.co.zelaurbana.dto;

import java.time.LocalDateTime;

import mz.co.zelaurbana.entity.AuditAction;
import mz.co.zelaurbana.entity.AuditLog;
import mz.co.zelaurbana.entity.User;

public record AuditLogResponse(
        Long id,
        Long actorId,
        String actorName,
        String actorEmail,
        String action,
        String actionLabel,
        String affectedEntity,
        String details,
        String ipAddress,
        LocalDateTime dateTime) {

    public static AuditLogResponse from(AuditLog auditLog) {
        User actor = auditLog.getActor();
        AuditAction action = auditLog.getAction();
        return new AuditLogResponse(
                auditLog.getAuditLogId(),
                actor != null ? actor.getUserId() : null,
                auditLog.getActorName(),
                auditLog.getActorEmail(),
                action != null ? action.name() : null,
                action != null ? action.label() : null,
                auditLog.getAffectedEntity(),
                auditLog.getDetails(),
                auditLog.getIpAddress(),
                auditLog.getDateTime());
    }
}
