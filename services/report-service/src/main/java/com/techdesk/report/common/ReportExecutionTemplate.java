package com.techdesk.report.common;

import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.report.jobs.service.ReportJobService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Runs a report with the sync-fast / async-slow contract (challenge task):
 * the computation starts on a background job thread; if it finishes within
 * {@code report.async.timeout-seconds} the endpoint returns 200 with the inline result,
 * otherwise it returns 202 + {jobId} and the job keeps running for later polling/download.
 */
@Component
public class ReportExecutionTemplate {

    private static final Logger log = LoggerFactory.getLogger(ReportExecutionTemplate.class);

    private final ReportJobService jobService;
    private final long timeoutSeconds;

    public ReportExecutionTemplate(ReportJobService jobService,
                                   @Value("${report.async.timeout-seconds:3}") long timeoutSeconds) {
        this.jobService = jobService;
        this.timeoutSeconds = timeoutSeconds;
    }

    public ResponseEntity<Object> execute(String reportType, String paramsJson,
                                          Supplier<Object> computation) {
        // Capture the request thread's tenant BEFORE handing off — the async thread can't see it.
        TenantContext.TenantInfo tenant = TenantContext.getRequired();
        UUID actorId = currentActorId();

        UUID jobId = jobService.createRunning(reportType, paramsJson, actorId);
        CompletableFuture<Object> future = jobService.runAsync(jobId, tenant, computation);

        try {
            Object result = future.get(timeoutSeconds, TimeUnit.SECONDS);
            return ResponseEntity.ok(result); // fast path
        } catch (TimeoutException te) {
            log.info("Report '{}' exceeded {}s — handed off to job {}", reportType, timeoutSeconds, jobId);
            return ResponseEntity.accepted().body(Map.of("jobId", jobId.toString(), "status", "RUNNING"));
        } catch (ExecutionException ee) {
            // The computation itself threw — surface the cause to the exception handler.
            Throwable cause = ee.getCause() != null ? ee.getCause() : ee;
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            throw new IllegalStateException("Report generation failed", cause);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Report generation interrupted"));
        }
    }

    private UUID currentActorId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) return null;
        try {
            return UUID.fromString(auth.getPrincipal().toString());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
