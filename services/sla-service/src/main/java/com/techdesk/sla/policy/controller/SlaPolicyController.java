package com.techdesk.sla.policy.controller;

import com.techdesk.sla.policy.dto.SlaPolicyRequest;
import com.techdesk.sla.policy.dto.SlaPolicyResponse;
import com.techdesk.sla.policy.service.SlaPolicyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * SLA policy administration. Company Admins configure how quickly tickets of a given
 * category + priority must be resolved. IT Managers may also view/manage policies.
 */
@RestController
@RequestMapping("/api/sla/policies")
public class SlaPolicyController {

    private final SlaPolicyService service;

    public SlaPolicyController(SlaPolicyService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
    public ResponseEntity<SlaPolicyResponse> createOrUpdate(@Valid @RequestBody SlaPolicyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createOrUpdatePolicy(request));
    }

    // categoryId is optional — the admin "SLA Settings" Policies tab lists every policy
    // across all categories in one table, and previously had no way to call this endpoint
    // without a mandatory categoryId (always 400'd on page load).
    @GetMapping
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
    public ResponseEntity<List<SlaPolicyResponse>> getByCategory(
            @RequestParam(value = "categoryId", required = false) UUID categoryId) {
        return ResponseEntity.ok(categoryId != null
                ? service.getPoliciesByCategory(categoryId)
                : service.getAllPolicies());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.deletePolicy(id);
        return ResponseEntity.noContent().build();
    }
}
