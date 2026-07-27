package com.techdesk.audit.auditlog.dto;

import com.techdesk.audit.auditlog.entity.AuditLog;

import java.time.LocalDateTime;
import java.util.UUID;

/** API view of an audit row. The signature is exposed so admins can eyeball / cross-check it. */
public record AuditLogResponse(
        UUID id,
        String tenantId,
        UUID actorId,
        String actorEmail,
        String action,
        String entityType,
        UUID entityId,
        String oldValue,
        String newValue,
        String ipAddress,
        String userAgent,
        LocalDateTime timestamp,
        String signature
) {
    public static AuditLogResponse from(AuditLog a) {
        return new AuditLogResponse(
                a.getId(), a.getTenantId(), a.getActorId(), a.getActorEmail(), a.getAction(),
                a.getEntityType(), a.getEntityId(), a.getOldValue(), a.getNewValue(),
                a.getIpAddress(), a.getUserAgent(), a.getTimestamp(), a.getSignature());
    }
}
