package com.techdesk.report.jobs.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/** Maps {@code report_jobs} (V28) — one async report request per row, isolated per tenant. */
@Entity
@Table(name = "report_jobs")
public class ReportJob {

    public enum Status { RUNNING, READY, FAILED }

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "report_type", nullable = false, length = 50)
    private String reportType;

    @Column(name = "params_json", columnDefinition = "TEXT")
    private String paramsJson;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "result_json", columnDefinition = "TEXT")
    private String resultJson;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "requested_by")
    private UUID requestedBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    protected ReportJob() {}

    public ReportJob(UUID id, String reportType, String paramsJson, UUID requestedBy) {
        this.id = id;
        this.reportType = reportType;
        this.paramsJson = paramsJson;
        this.requestedBy = requestedBy;
        this.status = Status.RUNNING.name();
        this.createdAt = LocalDateTime.now();
    }

    public void markReady(String resultJson) {
        this.status = Status.READY.name();
        this.resultJson = resultJson;
        this.completedAt = LocalDateTime.now();
    }

    public void markFailed(String errorMessage) {
        this.status = Status.FAILED.name();
        this.errorMessage = errorMessage;
        this.completedAt = LocalDateTime.now();
    }

    public UUID getId()             { return id; }
    public String getReportType()   { return reportType; }
    public String getParamsJson()   { return paramsJson; }
    public String getStatus()       { return status; }
    public String getResultJson()   { return resultJson; }
    public String getErrorMessage() { return errorMessage; }
    public UUID getRequestedBy()    { return requestedBy; }
    public LocalDateTime getCreatedAt()   { return createdAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
}
