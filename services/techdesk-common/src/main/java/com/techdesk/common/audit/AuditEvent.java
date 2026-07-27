package com.techdesk.common.audit;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Immutable audit payload published by a producing service on the request thread and consumed
 * asynchronously by {@link AuditLogListener}. Every field is captured at publish time (actor,
 * tenant, ip, user-agent all frozen here) so the async writer never depends on request-thread
 * ThreadLocals (SecurityContext / TenantContext / RequestContextHolder), which do not propagate
 * to the async executor.
 *
 * @param tenantId    owning tenant (== schema name); "public" for super-admin actors, may be null
 * @param actorId     acting user's id, or null for system/scheduler contexts
 * @param actorEmail  acting user's email if known (nullable)
 * @param action      required action verb, e.g. TICKET_STATUS_CHANGED
 * @param entityType  the kind of entity acted on (nullable)
 * @param entityId    the entity's id (nullable)
 * @param oldValue    prior state as a JSON string (nullable)
 * @param newValue    new state as a JSON string (nullable)
 * @param ipAddress   originating IP if a request was in scope (nullable)
 * @param userAgent   originating User-Agent if a request was in scope (nullable)
 * @param timestamp   event time, truncated to microseconds to match Postgres storage precision
 */
public record AuditEvent(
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
        LocalDateTime timestamp
) {
}
