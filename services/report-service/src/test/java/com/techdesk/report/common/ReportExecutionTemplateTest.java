package com.techdesk.report.common;

import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.report.jobs.service.ReportJobService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportExecutionTemplateTest {

    @Mock ReportJobService jobService;

    @BeforeEach
    void setTenant() {
        TenantContext.set(new TenantContext.TenantInfo("tenant_ats", "tenant_ats"));
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("execute — returns 200 with inline result when computation finishes within timeout")
    void fastPathReturns200() {
        UUID jobId = UUID.randomUUID();
        when(jobService.createRunning(eq("ticket-summary"), any(), any())).thenReturn(jobId);
        when(jobService.runAsync(eq(jobId), any(), any()))
                .thenReturn(CompletableFuture.completedFuture("RESULT"));

        ReportExecutionTemplate template = new ReportExecutionTemplate(jobService, 3);
        ResponseEntity<Object> resp = template.execute("ticket-summary", "p", () -> "RESULT");

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isEqualTo("RESULT");
    }

    @Test
    @DisplayName("execute — returns 202 + jobId when computation exceeds timeout")
    void slowPathReturns202() {
        UUID jobId = UUID.randomUUID();
        when(jobService.createRunning(any(), any(), any())).thenReturn(jobId);
        // Never-completing future + zero timeout => immediate TimeoutException => 202.
        when(jobService.runAsync(eq(jobId), any(), any())).thenReturn(new CompletableFuture<>());

        ReportExecutionTemplate template = new ReportExecutionTemplate(jobService, 0);
        ResponseEntity<Object> resp = template.execute("staff-performance", "p", () -> "SLOW");

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(resp.getBody().toString()).contains(jobId.toString());
    }

    @Test
    @DisplayName("execute — a failing computation surfaces the cause")
    void failurePropagates() {
        UUID jobId = UUID.randomUUID();
        when(jobService.createRunning(any(), any(), any())).thenReturn(jobId);
        when(jobService.runAsync(eq(jobId), any(), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("boom")));

        ReportExecutionTemplate template = new ReportExecutionTemplate(jobService, 3);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> template.execute("sla-breaches", "p", () -> { throw new IllegalStateException("boom"); }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("boom");
    }
}
