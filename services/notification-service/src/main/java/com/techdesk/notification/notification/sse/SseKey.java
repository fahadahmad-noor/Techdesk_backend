package com.techdesk.notification.notification.sse;

import java.util.UUID;

// Composite key for the SSE emitter registry — tenant + user.
// Keying by both fields ensures an event for (tenant_a, userX) can never
// be delivered to an emitter registered under (tenant_b, userX), even if
// the same UUID appears across tenants. Tenant isolation is structural here.
public record SseKey(String tenantSchema, UUID userId) {}
