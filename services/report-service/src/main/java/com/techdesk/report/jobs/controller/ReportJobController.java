package com.techdesk.report.jobs.controller;

import com.techdesk.report.jobs.dto.ReportJobStatusResponse;
import com.techdesk.report.jobs.service.ReportJobService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Poll + download endpoints for async report jobs (challenge task). */
@RestController
@RequestMapping("/api/reports/jobs")
public class ReportJobController {

    private final ReportJobService jobService;

    public ReportJobController(ReportJobService jobService) {
        this.jobService = jobService;
    }

    @GetMapping("/{jobId}/status")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
    public ResponseEntity<ReportJobStatusResponse> status(@PathVariable UUID jobId) {
        return ResponseEntity.ok(jobService.getStatus(jobId));
    }

    // Returns the stored report JSON verbatim once READY (404 if unknown, 409 if not ready).
    @GetMapping("/{jobId}/result")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
    public ResponseEntity<String> result(@PathVariable UUID jobId) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(jobService.getResultJson(jobId));
    }
}
