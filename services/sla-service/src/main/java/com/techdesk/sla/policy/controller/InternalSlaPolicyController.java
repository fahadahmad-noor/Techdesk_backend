package com.techdesk.sla.policy.controller;

import com.techdesk.sla.policy.dto.SlaPolicyResponse;
import com.techdesk.sla.policy.service.SlaDeadlineService;
import com.techdesk.sla.policy.service.SlaPolicyService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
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
    private final SlaDeadlineService deadlineService;

    public InternalSlaPolicyController(SlaPolicyService service, SlaDeadlineService deadlineService) {
        this.service = service;
        this.deadlineService = deadlineService;
    }

    @GetMapping("/policy")
    public ResponseEntity<SlaPolicyResponse> getPolicy(@RequestParam("categoryId") UUID categoryId,
                                                       @RequestParam("priority") String priority) {
        return service.getPolicyByCategoryAndPriority(categoryId, priority)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Business-hours-aware resolution deadline for a category + priority. 404 when no policy is
     * configured (ticket-service then creates the ticket without an SLA deadline). Preferred over
     * {@code /policy} + naive {@code now + hours} arithmetic on the caller side.
     */
    @GetMapping("/deadline")
    public ResponseEntity<LocalDateTime> getDeadline(@RequestParam("categoryId") UUID categoryId,
                                                     @RequestParam("priority") String priority) {
        return deadlineService.computeDeadline(categoryId, priority)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
