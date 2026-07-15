package com.techdesk.notification.notification.sse;

import com.techdesk.common.notification.NotificationType;
import com.techdesk.notification.notification.dto.response.NotificationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SseNotificationRegistryTest {

    private SseNotificationRegistry registry;
    private final UUID userId = UUID.randomUUID();
    private final String tenant = "tenant_a";
    private final String otherTenant = "tenant_b";

    @BeforeEach
    void setUp() {
        registry = new SseNotificationRegistry();
    }

    @Test
    void register_addsEmitter() {
        registry.register(tenant, userId);
        assertThat(registry.emitterCount(tenant, userId)).isEqualTo(1);
    }

    @Test
    void multipleTabs_allRegistered() {
        registry.register(tenant, userId);
        registry.register(tenant, userId);
        assertThat(registry.emitterCount(tenant, userId)).isEqualTo(2);
    }

    @Test
    void push_toSameTenantUser_succeeds() {
        registry.register(tenant, userId);
        NotificationResponse payload = new NotificationResponse(
                UUID.randomUUID(), userId, "title", "body",
                NotificationType.GENERAL, false, LocalDateTime.now()
        );
        // push should not throw even if the emitter cannot send (tests verify registry logic, not actual HTTP)
        registry.push(tenant, userId, payload);
    }

    @Test
    void push_toDifferentTenant_doesNotReachWrongEmitter() {
        // Register userId under tenant_a; push to tenant_b with the SAME userId.
        // The tenant_a emitter must never receive it — isolation is structural via SseKey.
        registry.register(tenant, userId);

        NotificationResponse payload = new NotificationResponse(
                UUID.randomUUID(), userId, "title", "body",
                NotificationType.GENERAL, false, LocalDateTime.now()
        );

        // Push to a different tenant — should be a no-op (no emitter under tenant_b+userId)
        registry.push(otherTenant, userId, payload);

        // The tenant_a emitter is still alive (not removed by the push for tenant_b)
        assertThat(registry.emitterCount(tenant, userId)).isEqualTo(1);
    }

    @Test
    void push_toUnregisteredKey_isNoOp() {
        // Pushing to a key with no emitters registered should not throw.
        NotificationResponse payload = new NotificationResponse(
                UUID.randomUUID(), userId, "title", "body",
                NotificationType.GENERAL, false, LocalDateTime.now()
        );
        registry.push(tenant, UUID.randomUUID(), payload); // random user has no emitter
        // If we get here without exception, the test passes.
    }
}
