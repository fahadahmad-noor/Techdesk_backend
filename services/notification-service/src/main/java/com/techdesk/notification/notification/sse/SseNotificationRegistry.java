package com.techdesk.notification.notification.sse;

import com.techdesk.notification.notification.dto.response.NotificationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

// Thread-safe registry of SSE emitters keyed by (tenantSchema, userId).
// A user may have multiple tabs open, so each key maps to a list of emitters.
// Scaling note: this registry is in-memory per JVM instance. Horizontal scaling
// would require a shared fan-out bus (Redis pub/sub is already in docker-compose
// for the JWT blacklist — the natural upgrade path). Conscious Week-3 decision.
@Component
public class SseNotificationRegistry {

    private static final Logger log = LoggerFactory.getLogger(SseNotificationRegistry.class);

    private final Map<SseKey, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    @Value("${sse.timeout-ms:1800000}")
    private long timeoutMs;

    public SseEmitter register(String tenantSchema, UUID userId) {
        SseKey key = new SseKey(tenantSchema, userId);
        SseEmitter emitter = new SseEmitter(timeoutMs);

        emitters.computeIfAbsent(key, k -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable cleanup = () -> removeEmitter(key, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> removeEmitter(key, emitter));

        log.debug("SSE emitter registered for tenant={} user={}", tenantSchema, userId);
        return emitter;
    }

    public void push(String tenantSchema, UUID userId, NotificationResponse payload) {
        SseKey key = new SseKey(tenantSchema, userId);
        List<SseEmitter> targets = emitters.get(key);
        if (targets == null || targets.isEmpty()) return;

        List<SseEmitter> dead = new java.util.ArrayList<>();
        for (SseEmitter emitter : targets) {
            try {
                emitter.send(SseEmitter.event().name("notification").data(payload));
            } catch (IOException e) {
                log.warn("SSE send failed for tenant={} user={}, removing emitter", tenantSchema, userId);
                dead.add(emitter);
            }
        }
        targets.removeAll(dead);
    }

    private void removeEmitter(SseKey key, SseEmitter emitter) {
        List<SseEmitter> list = emitters.get(key);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) emitters.remove(key);
        }
    }

    // Exposed for testing — returns the live count of emitters for a key.
    int emitterCount(String tenantSchema, UUID userId) {
        List<SseEmitter> list = emitters.get(new SseKey(tenantSchema, userId));
        return list == null ? 0 : list.size();
    }
}
