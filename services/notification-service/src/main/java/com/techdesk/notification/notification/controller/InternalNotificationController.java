package com.techdesk.notification.notification.controller;

import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.notification.notification.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Internal ingestion endpoint — NOT gateway-routed, reached via lb://notification-service.
// Producer services (ticket, gadget, asset) POST here; this controller fans out to all channels.
@RestController
@RequestMapping("/internal/notification-events")
public class InternalNotificationController {

    private final NotificationService notificationService;

    public InternalNotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping
    public ResponseEntity<Void> ingest(@RequestBody NotificationEventRequest event) {
        // Pull the tenant schema from the JWT-populated TenantContext for SSE registry keying.
        String tenantSchema = TenantContext.get() != null
                ? TenantContext.get().schemaName()
                : "public";
        notificationService.ingest(event, tenantSchema);
        return ResponseEntity.ok().build();
    }
}
