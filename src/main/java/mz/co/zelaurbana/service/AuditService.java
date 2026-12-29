package mz.co.zelaurbana.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.entity.AuditAction;
import mz.co.zelaurbana.entity.AuditLog;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.repository.AuditLogRepository;

@Service
public class AuditService {

    private static final int ACTOR_NAME_MAX_LENGTH = 100;
    private static final int ACTOR_EMAIL_MAX_LENGTH = 45;
    private static final int AFFECTED_ENTITY_MAX_LENGTH = 70;
    private static final int DETAILS_MAX_LENGTH = 100;
    private static final int IP_ADDRESS_MAX_LENGTH = 30;
    private static final String DEFAULT_IP_ADDRESS = "internal";

    private final AuditLogRepository auditLogRepository;
    private final AccessService accessService;

    public AuditService(AuditLogRepository auditLogRepository, AccessService accessService) {
        this.auditLogRepository = auditLogRepository;
        this.accessService = accessService;
    }

    /**
     * Regista uma acção de auditoria no contexto da transacção em curso.
     * O autor fica ligado à tabela de utilizadores e os seus dados são
     * preservados em snapshot para manter o histórico após remoção.
     */
    @Transactional
    public void record(User actor, AuditAction action, String affectedEntity, String details) {
        if (actor == null || actor.getUserId() == null) {
            throw new BadRequestException("Autor da acção de auditoria não identificado");
        }
        if (action == null) {
            throw new BadRequestException("Acção de auditoria obrigatória");
        }
        AuditLog auditLog = new AuditLog();
        auditLog.setActor(actor);
        auditLog.setActorName(truncate(actor.fullName(), ACTOR_NAME_MAX_LENGTH));
        auditLog.setActorEmail(truncate(actor.getEmail(), ACTOR_EMAIL_MAX_LENGTH));
        auditLog.setAction(action);
        auditLog.setAffectedEntity(truncate(affectedEntity, AFFECTED_ENTITY_MAX_LENGTH));
        auditLog.setDetails(truncate(details, DETAILS_MAX_LENGTH));
        auditLog.setIpAddress(currentIpAddress());
        auditLog.setDateTime(LocalDateTime.now());
        auditLogRepository.save(auditLog);
    }

    @Transactional(readOnly = true)
    public List<AuditLog> search(Long requesterId, String action, Long actorId,
            String affectedEntity) {
        accessService.requirePermission(requesterId, Permissions.VIEW_AUDIT_LOGS);
        AuditAction parsedAction = parseAction(action);
        String entity = affectedEntity == null || affectedEntity.isBlank()
                ? null
                : affectedEntity.trim();
        return auditLogRepository.search(parsedAction, actorId, entity);
    }

    @Transactional
    public void detachActor(Long userId) {
        auditLogRepository.detachActor(userId);
    }

    private static AuditAction parseAction(String action) {
        if (action == null || action.isBlank()) {
            return null;
        }
        try {
            return AuditAction.valueOf(action.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Acção de auditoria inválida: " + action);
        }
    }

    private static String currentIpAddress() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return DEFAULT_IP_ADDRESS;
        }
        HttpServletRequest request = attributes.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String first = forwarded.split(",")[0].trim();
            if (!first.isEmpty()) {
                return truncate(first, IP_ADDRESS_MAX_LENGTH);
            }
        }
        String remoteAddress = request.getRemoteAddr();
        if (remoteAddress == null || remoteAddress.isBlank()) {
            return DEFAULT_IP_ADDRESS;
        }
        return truncate(remoteAddress, IP_ADDRESS_MAX_LENGTH);
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
