package com.techdesk.sla.workinghours.controller;

import com.techdesk.sla.workinghours.dto.WorkingHoursRequest;
import com.techdesk.sla.workinghours.dto.WorkingHoursResponse;
import com.techdesk.sla.workinghours.service.TenantWorkingHoursService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Tenant working-hours administration — drives the business-hours-aware SLA timer. */
@RestController
@RequestMapping("/api/sla/working-hours")
public class TenantWorkingHoursController {

    private final TenantWorkingHoursService service;

    public TenantWorkingHoursController(TenantWorkingHoursService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
    public ResponseEntity<List<WorkingHoursResponse>> getSchedule() {
        return ResponseEntity.ok(service.getSchedule());
    }

    @PutMapping
    @PreAuthorize("hasRole('COMPANY_ADMIN')")
    public ResponseEntity<List<WorkingHoursResponse>> replaceSchedule(
            @Valid @RequestBody List<WorkingHoursRequest> days) {
        return ResponseEntity.ok(service.replaceSchedule(days));
    }
}
