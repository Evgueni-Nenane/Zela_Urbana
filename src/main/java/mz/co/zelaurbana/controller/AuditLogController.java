package mz.co.zelaurbana.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import mz.co.zelaurbana.dto.AuditLogResponse;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.service.AuditService;

@RestController
@RequestMapping("/audit-logs")
public class AuditLogController {

    private final AuditService auditService;

    public AuditLogController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public List<AuditLogResponse> list(@AuthenticationPrincipal User actor,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) Long actorId,
            @RequestParam(required = false) String affectedEntity) {
        Long requesterId = actor == null ? null : actor.getUserId();
        return auditService.search(requesterId, action, actorId, affectedEntity).stream()
                .map(AuditLogResponse::from)
                .toList();
    }
}
