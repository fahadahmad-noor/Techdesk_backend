package com.techdesk.sla.client;

import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.sla.config.InternalServiceClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

// Best-effort Feign client for sending SLA warning/breach events to notification-service.
@FeignClient(
        name = "notification-service",
        path = "/internal/notification-events",
        configuration = InternalServiceClientConfig.class
)
public interface NotificationClient {

    @PostMapping
    void send(@RequestBody NotificationEventRequest event);
}
