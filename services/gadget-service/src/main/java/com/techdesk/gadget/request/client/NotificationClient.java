package com.techdesk.gadget.request.client;

import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.gadget.config.InternalServiceClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

// Feign client for sending best-effort notifications.
@FeignClient(
        name = "notification-service",
        path = "/internal/notification-events",
        configuration = InternalServiceClientConfig.class
)
public interface NotificationClient {

    @PostMapping
    void send(@RequestBody NotificationEventRequest event);
}
