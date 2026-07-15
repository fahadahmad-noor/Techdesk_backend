package com.techdesk.file.attachment.client;

import com.techdesk.file.attachment.dto.internal.ParentAccessInfo;
import com.techdesk.file.config.InternalServiceClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

// Feign client for resolving who is allowed to access a ticket's attachments.
@FeignClient(
        name = "ticket-service",
        path = "/internal/tickets",
        configuration = InternalServiceClientConfig.class
)
public interface TicketClient {

    @GetMapping("/{id}/access-info")
    ParentAccessInfo getAccessInfo(@PathVariable UUID id);
}
