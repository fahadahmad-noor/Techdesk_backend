package com.techdesk.file.attachment.client;

import com.techdesk.file.attachment.dto.internal.ParentAccessInfo;
import com.techdesk.file.config.InternalServiceClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

// Feign client for resolving who is allowed to access a gadget request's attachments.
@FeignClient(
        name = "gadget-service",
        path = "/internal/gadget-requests",
        configuration = InternalServiceClientConfig.class
)
public interface GadgetRequestClient {

    @GetMapping("/{id}/access-info")
    ParentAccessInfo getAccessInfo(@PathVariable UUID id);
}
