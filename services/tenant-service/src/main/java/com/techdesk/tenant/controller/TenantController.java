package com.techdesk.tenant.controller;

import com.techdesk.tenant.dto.request.CreateTenantRequest;
import com.techdesk.tenant.dto.request.UpdateTenantStatusRequest;
import com.techdesk.tenant.dto.response.TenantResponse;
import com.techdesk.tenant.dto.response.TenantSummaryResponse;
import com.techdesk.tenant.entity.TenantStatus;
import com.techdesk.tenant.service.TenantService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

// All endpoints require SUPER_ADMIN — enforced at both URL level (SecurityConfig) and method level (@PreAuthorize)
@RestController
@RequestMapping("/api/tenants")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class TenantController {

    private final TenantService tenantService;

    public TenantController(TenantService tenantService) {
        this.tenantService = tenantService;
    }

    // Returns TenantResponse (includes adminEmail) — only available at creation time
    @PostMapping
    public ResponseEntity<TenantResponse> createTenant(@Valid @RequestBody CreateTenantRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tenantService.createTenant(request));
    }

    // Returns paginated TenantSummaryResponse — adminEmail is not stored so not returned here
    @GetMapping
    public ResponseEntity<Page<TenantSummaryResponse>> getAllTenants(
            @RequestParam(required = false) TenantStatus status,
            @PageableDefault(size = 20) Pageable pageable) {

        return ResponseEntity.ok(tenantService.getAllTenants(status, pageable));
    }

    // Fetch a single tenant by ID — returns 404 if not found
    @GetMapping("/{id}")
    public ResponseEntity<TenantSummaryResponse> getTenantById(@PathVariable UUID id) {
        return ResponseEntity.ok(tenantService.getTenantById(id));
    }

    // @Pattern on UpdateTenantStatusRequest guarantees status is ACTIVE|SUSPENDED — valueOf() is safe
    @PatchMapping("/{id}/status")
    public ResponseEntity<TenantSummaryResponse> updateTenantStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateTenantStatusRequest request) {

        return ResponseEntity.ok(tenantService.updateTenantStatus(id, request));
    }
}
