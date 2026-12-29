package mz.co.zelaurbana.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.AuditAction;
import mz.co.zelaurbana.entity.AuditLog;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            select a from AuditLog a
            left join fetch a.actor actor
            where (:action is null or a.action = :action)
              and (:actorId is null or actor.userId = :actorId)
              and (:affectedEntity is null or a.affectedEntity = :affectedEntity)
            order by a.dateTime desc, a.auditLogId desc
            """)
    List<AuditLog> search(@Param("action") AuditAction action,
            @Param("actorId") Long actorId,
            @Param("affectedEntity") String affectedEntity);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AuditLog a set a.actor = null where a.actor.userId = :userId")
    int detachActor(@Param("userId") Long userId);
}
