package com.techdesk.audit.auditlog.repository;

import com.techdesk.audit.auditlog.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Read access to public.audit_logs. Every method is tenant-scoped by an explicit {@code tenantId}
 * parameter — there is no unscoped finder, so a caller can never read another tenant's trail.
 * Optional filters use the {@code (:param IS NULL OR column = :param)} idiom.
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    @Query("""
            SELECT a FROM AuditLog a
            WHERE a.tenantId = :tenantId
              AND (:entityType IS NULL OR a.entityType = :entityType)
              AND (:actorId IS NULL OR a.actorId = :actorId)
              AND a.timestamp >= :from
              AND a.timestamp <= :to
            ORDER BY a.timestamp DESC
            """)
    Page<AuditLog> search(@Param("tenantId") String tenantId,
                          @Param("entityType") String entityType,
                          @Param("actorId") UUID actorId,
                          @Param("from") LocalDateTime from,
                          @Param("to") LocalDateTime to,
                          Pageable pageable);

    // Full (unpaged) fetch for verification over a time window; ordered for a stable report.
    @Query("""
            SELECT a FROM AuditLog a
            WHERE a.tenantId = :tenantId
              AND a.timestamp >= :from
              AND a.timestamp <= :to
            ORDER BY a.timestamp ASC
            """)
    List<AuditLog> findForVerification(@Param("tenantId") String tenantId,
                                       @Param("from") LocalDateTime from,
                                       @Param("to") LocalDateTime to);
}
