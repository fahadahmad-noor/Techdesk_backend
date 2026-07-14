package com.techdesk.gadget.request.client;

import com.techdesk.gadget.request.client.dto.AssetAvailabilityResponse;
import com.techdesk.gadget.request.client.dto.ReserveAssetRequest;
import com.techdesk.gadget.config.InternalServiceClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.UUID;

// Feign client for checking and reserving assets synchronously.
@FeignClient(
        name = "asset-service",
        path = "/internal/assets",
        configuration = InternalServiceClientConfig.class
)
public interface AssetClient {

    @GetMapping("/availability")
    AssetAvailabilityResponse checkAvailability(@RequestParam String category);

    @PostMapping("/{id}/reserve")
    void reserve(@PathVariable UUID id, @RequestBody ReserveAssetRequest body);
}
