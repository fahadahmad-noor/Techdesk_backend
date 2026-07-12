package com.techdesk.asset.asset.client;

import com.techdesk.asset.config.InternalServiceClientConfig;
import com.techdesk.common.notification.NotificationEventRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Feign client to notification-service's internal ingestion endpoint. Used by the
 * warranty-expiry job to notify IT Managers. Calls are made best-effort by the caller —
 * a notification-service outage must never break asset operations.
 */
@FeignClient(
        name = "notification-service",
        path = "/internal/notification-events",
        configuration = InternalServiceClientConfig.class
)
public interface NotificationClient {

    @PostMapping
    void send(@RequestBody NotificationEventRequest event);
}
