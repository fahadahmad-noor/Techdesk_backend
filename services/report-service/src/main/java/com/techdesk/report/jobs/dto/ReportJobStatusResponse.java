package com.techdesk.report.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.techdesk.report.jobs.entity.ReportJob;

import java.time.LocalDateTime;
import java.util.UUID;

/** Poll response for an async report job. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ReportJobStatusResponse(
        UUID jobId,
        String status,
        String errorMessage,
        LocalDateTime createdAt,
        LocalDateTime completedAt
) {
    public static ReportJobStatusResponse from(ReportJob job) {
        return new ReportJobStatusResponse(
                job.getId(), job.getStatus(), job.getErrorMessage(),
                job.getCreatedAt(), job.getCompletedAt());
    }
}
