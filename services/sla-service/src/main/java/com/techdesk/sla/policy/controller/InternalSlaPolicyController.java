package com.techdesk.sla.policy.controller;

import com.techdesk.sla.policy.dto.SlaPolicyResponse;
import com.techdesk.sla.policy.service.SlaPolicyService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Internal lookup endpoint reached via lb://sla-service (NOT gateway-routed). Called by
 * ticket-service at ticket-creation time to resolve the resolution SLA for the ticket's
 * category + priority. Tenant scoping comes from the forwarded JWT (TenantContext).
 */
@RestController
@RequestMapping("/internal/sla")
public class InternalSlaPolicyController {

    private final SlaPolicyService service;

    public InternalSlaPolicyController(SlaPolicyService service) {
        this.service = service;
    }

    @GetMapping("/policy")
    public ResponseEntity<SlaPolicyResponse> getPolicy(@RequestParam("categoryId") UUID categoryId,
                                                       @RequestParam("priority") String priority) {
        return service.getPolicyByCategoryAndPriority(categoryId, priority)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
