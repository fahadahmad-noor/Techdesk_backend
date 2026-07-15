package com.techdesk.notification.notification.controller;

import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.common.security.RequiresPermission;
import com.techdesk.notification.notification.dto.response.NotificationResponse;
import com.techdesk.notification.notification.service.NotificationService;
import com.techdesk.notification.notification.sse.SseNotificationRegistry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.UUID;

// Public API for notifications — all reads are scoped to the authenticated user, never trusting
// a userId from the client request body.
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final SseNotificationRegistry sseRegistry;

    public NotificationController(NotificationService notificationService,
                                  SseNotificationRegistry sseRegistry) {
        this.notificationService = notificationService;
        this.sseRegistry = sseRegistry;
    }

    @GetMapping
    @RequiresPermission("NOTIFICATION_READ")
    public Page<NotificationResponse> list(
            Authentication auth,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return notificationService.listForUser(principalId(auth), pageable);
    }

    @GetMapping("/unread-count")
    @RequiresPermission("NOTIFICATION_READ")
    public ResponseEntity<Map<String, Long>> unreadCount(Authentication auth) {
        long count = notificationService.unreadCount(principalId(auth));
        return ResponseEntity.ok(Map.of("count", count));
    }

    @PatchMapping("/{id}/read")
    @RequiresPermission("NOTIFICATION_READ")
    public NotificationResponse markRead(@PathVariable UUID id, Authentication auth) {
        return notificationService.markRead(id, principalId(auth));
    }

    // SSE stream endpoint — browser connects here to receive real-time events.
    // Auth note: @microsoft/fetch-event-source is used client-side so the JWT can be
    // sent as a header (standard EventSource cannot do this). JwtAuthenticationFilter applies.
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(Authentication auth) {
        String tenantSchema = TenantContext.get() != null
                ? TenantContext.get().schemaName()
                : "public";
        return sseRegistry.register(tenantSchema, principalId(auth));
    }

    private UUID principalId(Authentication auth) {
        return UUID.fromString(auth.getName());
    }
}
