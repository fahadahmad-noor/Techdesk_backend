package com.techdesk.audit.auditlog.controller;

import com.techdesk.audit.auditlog.dto.AuditLogResponse;
import com.techdesk.audit.auditlog.dto.VerificationResponse;
import com.techdesk.audit.auditlog.service.AuditQueryService;
import com.techdesk.audit.common.DateRange;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Tenant-scoped audit trail read + integrity verification. Both endpoints are restricted to
 * management roles; the tenant is resolved from the JWT, never from a parameter.
 */
@RestController
@RequestMapping("/api/audit-logs")
@PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
public class AuditLogController {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditQueryService auditQueryService;

    public AuditLogController(AuditQueryService auditQueryService) {
        this.auditQueryService = auditQueryService;
    }

    @GetMapping
    public Page<AuditLogResponse> list(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) UUID actorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {

        DateRange range = DateRange.of(from, to);
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size));
        return auditQueryService.list(entityType, actorId, range, pageable);
    }

    @GetMapping("/verify")
    public ResponseEntity<VerificationResponse> verify(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

        DateRange range = DateRange.of(from, to);
        // 200 always — verification is a report, not an error, even when tampering is found.
        return ResponseEntity.ok(auditQueryService.verify(range));
    }

    private int clampSize(int size) {
        if (size < 1) return 1;
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
