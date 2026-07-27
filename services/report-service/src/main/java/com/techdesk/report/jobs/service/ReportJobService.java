package com.techdesk.report.jobs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.report.jobs.dto.ReportJobStatusResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Orchestrates async report generation. The heavy computation runs on the {@code reportExecutor}
 * pool; because that pool thread does NOT inherit the request's ThreadLocals, {@link #runAsync}
 * re-establishes the {@link TenantContext} first and clears it in a finally block. All DB writes
 * are delegated to {@link ReportJobStore} (a separate bean) so their transactions apply on the
 * async thread.
 */
@Service
public class ReportJobService {

    private static final Logger log = LoggerFactory.getLogger(ReportJobService.class);

    private final ReportJobStore store;
    private final ObjectMapper objectMapper;

    public ReportJobService(ReportJobStore store, ObjectMapper objectMapper) {
        this.store = store;
        this.objectMapper = objectMapper;
    }

    public UUID createRunning(String reportType, String paramsJson, UUID requestedBy) {
        return store.createRunning(reportType, paramsJson, requestedBy);
    }

    /**
     * Runs the report computation on a pooled thread, persists the result to the job row, and
     * completes the returned future with the report payload (or exceptionally on failure).
     *
     * @param tenant the tenant captured from the request thread — MUST be re-set here.
     */
    @Async("reportExecutor")
    public CompletableFuture<Object> runAsync(UUID jobId, TenantContext.TenantInfo tenant,
                                              Supplier<Object> computation) {
        try {
            TenantContext.set(tenant);
            Object result = computation.get();
            store.markReady(jobId, objectMapper.writeValueAsString(result));
            return CompletableFuture.completedFuture(result);
        } catch (Exception ex) {
            log.warn("Report job {} failed: {}", jobId, ex.getMessage());
            safeMarkFailed(jobId, ex.getMessage());
            return CompletableFuture.failedFuture(ex);
        } finally {
            TenantContext.clear();
        }
    }

    public ReportJobStatusResponse getStatus(UUID jobId) {
        return store.getStatus(jobId);
    }

    public String getResultJson(UUID jobId) {
        return store.getResultJson(jobId);
    }

    private void safeMarkFailed(UUID jobId, String message) {
        try {
            store.markFailed(jobId, message);
        } catch (Exception ex) {
            log.error("Could not mark report job {} as FAILED: {}", jobId, ex.getMessage());
        }
    }
}
