package com.techdesk.common.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;

/**
 * Subscribes to {@link AuditEvent}s and persists them off the request thread. Runs on the
 * dedicated {@code auditExecutor} so audit I/O never adds latency to the business request.
 *
 * <p>Best-effort by design: a failure to write audit must never roll back or break the business
 * flow that triggered it, so writer exceptions are logged and swallowed.</p>
 */
public class AuditLogListener {

    private static final Logger log = LoggerFactory.getLogger(AuditLogListener.class);

    private final AuditLogWriter writer;

    public AuditLogListener(AuditLogWriter writer) {
        this.writer = writer;
    }

    @Async("auditExecutor")
    @EventListener
    public void onAuditEvent(AuditEvent event) {
        try {
            writer.write(event);
        } catch (Exception ex) {
            log.error("Failed to persist audit event action={} entityType={} entityId={}",
                    event.action(), event.entityType(), event.entityId(), ex);
        }
    }
}
