package com.techdesk.ticket.ticket.client;

import com.techdesk.ticket.config.InternalServiceClientConfig;
import com.techdesk.ticket.ticket.client.dto.SlaPolicyResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Looks up the SLA policy for a category + priority from sla-service (internal, non-gateway route)
 * so ticket-service can stamp {@code sla_due_at} at creation. Returns 404 when no policy exists.
 */
@FeignClient(
        name = "sla-service",
        path = "/internal/sla",
        configuration = InternalServiceClientConfig.class
)
public interface SlaClient {

    @GetMapping("/policy")
    ResponseEntity<SlaPolicyResponse> getPolicy(@RequestParam("categoryId") UUID categoryId,
                                                @RequestParam("priority") String priority);

    /**
     * Business-hours-aware resolution deadline computed by sla-service (which owns the tenant's
     * working hours + holiday calendar). Preferred over getPolicy() + naive now+hours arithmetic.
     * 404 when no policy exists for this category/priority.
     */
    @GetMapping("/deadline")
    ResponseEntity<LocalDateTime> getDeadline(@RequestParam("categoryId") UUID categoryId,
                                              @RequestParam("priority") String priority);
}
