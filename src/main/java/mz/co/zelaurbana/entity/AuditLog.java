package mz.co.zelaurbana.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
public class AuditLog {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long auditLogId;

    @Column(nullable = false, length = 50)
    private String action;

    @Column(nullable = false, length = 70)
    private String affectedEntity;

    @Column(nullable = false, length = 100)
    private String details;

    @Column(nullable = false, length = 30)
    private String ipAddress;

    @Column(nullable = false)
    private LocalDateTime dateTime;
    
}
