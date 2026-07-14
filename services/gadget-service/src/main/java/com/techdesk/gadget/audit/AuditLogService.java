package com.techdesk.gadget.audit;

import com.techdesk.common.multitenancy.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.UUID;

// Writes immutable audit entries and supports old/new state for replay.
@Service
public class AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    // Records an audit entry without old/new state.
    public void record(String action, String entityType, UUID entityId) {
        record(action, entityType, entityId, null, null);
    }

    // Records an audit entry with old and new state transition data for replay.
    public void record(String action, String entityType, UUID entityId,
                       String oldValue, String newValue) {
        try {
            AuditLog entry = new AuditLog(
                    UUID.randomUUID(),
                    currentTenantId(),
                    currentActorId(),
                    null,
                    action,
                    entityType,
                    entityId,
                    oldValue,
                    newValue,
                    currentHeader("X-Forwarded-For"),
                    currentHeader("User-Agent"),
                    LocalDateTime.now()
            );
            auditLogRepository.save(entry);
        } catch (Exception ex) {
            log.error("Failed to write audit log action={} entityType={} entityId={}",
                    action, entityType, entityId, ex);
        }
    }

    private String currentTenantId() {
        TenantContext.TenantInfo t = TenantContext.get();
        return t != null ? t.tenantId() : null;
    }

    private UUID currentActorId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) return null;
        try {
            return UUID.fromString(auth.getPrincipal().toString());
        } catch (IllegalArgumentException ex) {
            return null;   // non-UUID principal (e.g. system/scheduled context)
        }
    }

    private String currentHeader(String name) {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes servletAttrs) {
            return servletAttrs.getRequest().getHeader(name);
        }
        return null;
    }
}
