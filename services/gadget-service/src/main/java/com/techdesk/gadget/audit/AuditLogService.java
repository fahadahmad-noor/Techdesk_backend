package com.techdesk.gadget.audit;

import com.techdesk.common.audit.AuditEventPublisher;
import org.springframework.stereotype.Service;

import java.util.UUID;

// Thin adapter kept so existing call sites (auditLogService.record(...)) stay unchanged. Delegates
// to the shared AuditEventPublisher, which enriches + publishes an AuditEvent that the shared async
// listener signs (HMAC-SHA256) and persists to public.audit_logs. See com.techdesk.common.audit.
@Service
public class AuditLogService {

    private final AuditEventPublisher auditEventPublisher;

    public AuditLogService(AuditEventPublisher auditEventPublisher) {
        this.auditEventPublisher = auditEventPublisher;
    }

    public void record(String action, String entityType, UUID entityId) {
        auditEventPublisher.publish(action, entityType, entityId);
    }

    public void record(String action, String entityType, UUID entityId,
                       String oldValue, String newValue) {
        auditEventPublisher.publish(action, entityType, entityId, oldValue, newValue);
    }
}
