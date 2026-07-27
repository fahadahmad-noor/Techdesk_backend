package com.techdesk.sla.workinghours.controller;

import com.techdesk.sla.workinghours.dto.HolidayRequest;
import com.techdesk.sla.workinghours.dto.HolidayResponse;
import com.techdesk.sla.workinghours.service.TenantHolidayService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Per-tenant public-holiday configuration. Managed by COMPANY_ADMIN or IT_MANAGER — the
 * Company Admin owns overall configuration while the IT Manager owns SLA operations, and
 * holidays directly shift SLA deadlines, so both roles may configure them.
 */
@RestController
@RequestMapping("/api/sla/holidays")
public class TenantHolidayController {

    private final TenantHolidayService service;

    public TenantHolidayController(TenantHolidayService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
    public ResponseEntity<List<HolidayResponse>> list() {
        return ResponseEntity.ok(service.list());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
    public ResponseEntity<HolidayResponse> add(@Valid @RequestBody HolidayRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.add(request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
