package com.techdesk.common.audit;

import com.techdesk.common.multitenancy.TenantContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Thin facade the producing services call. It enriches the audit event from the CURRENT request
 * thread — actor from SecurityContext, tenant from TenantContext, ip/user-agent from the active
 * HttpServletRequest — freezes them into an immutable {@link AuditEvent}, and publishes it as a
 * Spring ApplicationEvent. {@link AuditLogListener} then persists it asynchronously.
 *
 * <p>All context reads happen HERE, synchronously, so the async listener never has to touch
 * ThreadLocals (which don't propagate across the executor boundary).</p>
 */
public class AuditEventPublisher {

    private final ApplicationEventPublisher eventPublisher;

    public AuditEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    /** Publishes a simple action audit with no state diff. */
    public void publish(String action, String entityType, UUID entityId) {
        publish(action, entityType, entityId, null, null);
    }

    /** Publishes an audit event carrying an old/new state transition (JSON strings). */
    public void publish(String action, String entityType, UUID entityId,
                        String oldValueJson, String newValueJson) {
        AuditEvent event = new AuditEvent(
                currentTenantId(),
                currentActorId(),
                null,
                action,
                entityType,
                entityId,
                oldValueJson,
                newValueJson,
                currentHeader("X-Forwarded-For"),
                currentHeader("User-Agent"),
                AuditSignatureService.normalizeTimestamp(LocalDateTime.now())
        );
        eventPublisher.publishEvent(event);
    }

    /**
     * Publishes with an EXPLICIT actor and tenant, for contexts where the request-thread
     * SecurityContext/TenantContext aren't yet populated — e.g. auth-service security events
     * (login, token replay) that fire before/around authentication.
     */
    public void publishWithActor(String tenantId, UUID actorId, String action,
                                 String entityType, UUID entityId) {
        AuditEvent event = new AuditEvent(
                tenantId,
                actorId,
                null,
                action,
                entityType,
                entityId,
                null,
                null,
                currentHeader("X-Forwarded-For"),
                currentHeader("User-Agent"),
                AuditSignatureService.normalizeTimestamp(LocalDateTime.now())
        );
        eventPublisher.publishEvent(event);
    }

    private String currentTenantId() {
        TenantContext.TenantInfo t = TenantContext.get();
        return t != null ? t.tenantId() : null;
    }

    private UUID currentActorId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) {
            return null;
        }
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
