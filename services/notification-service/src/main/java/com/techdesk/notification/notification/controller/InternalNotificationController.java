package com.techdesk.notification.notification.controller;

import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.notification.notification.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Internal ingestion endpoint — NOT gateway-routed, reached via lb://notification-service.
// Producer services (ticket, gadget, asset, sla) POST here; this controller fans out to all channels.
@RestController
@RequestMapping("/internal/notification-events")
public class InternalNotificationController {

    private final NotificationService notificationService;

    public InternalNotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping
    public ResponseEntity<Void> ingest(@RequestBody NotificationEventRequest event,
                                       @RequestHeader(value = "X-Tenant-Schema", required = false) String tenantSchemaHeader,
                                       @RequestHeader(value = "X-Tenant-ID", required = false) String tenantIdHeader) {
        // Two kinds of callers reach this endpoint:
        //   1. User-request-driven producers (ticket/gadget/asset controllers) forward the caller's
        //      JWT, so JwtAuthenticationFilter has already populated TenantContext.
        //   2. Scheduler-driven producers (sla breach/warning, asset warranty) run on a background
        //      thread with NO JWT — they propagate the tenant only via the X-Tenant-Schema header.
        // For case 2 we must set TenantContext from the header, otherwise Hibernate routes the write
        // to the "public" schema (where the notifications table doesn't exist).
        if (TenantContext.get() == null && tenantSchemaHeader != null && !tenantSchemaHeader.isBlank()) {
            String tenantId = (tenantIdHeader != null && !tenantIdHeader.isBlank())
                    ? tenantIdHeader : tenantSchemaHeader;
            TenantContext.set(new TenantContext.TenantInfo(tenantId, tenantSchemaHeader));
        }

        String tenantSchema = TenantContext.get() != null
                ? TenantContext.get().schemaName()
                : "public";
        notificationService.ingest(event, tenantSchema);
        return ResponseEntity.ok().build();
    }
}
