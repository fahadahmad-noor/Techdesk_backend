package com.techdesk.report.jobs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.techdesk.common.multitenancy.TenantContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ReportJobServiceTest {

    @Mock ReportJobStore store;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final TenantContext.TenantInfo tenant = new TenantContext.TenantInfo("tenant_ats", "tenant_ats");

    @Test
    @DisplayName("runAsync — sets tenant, runs computation, stores serialized result, clears context")
    void runsAndStoresResult() throws Exception {
        ReportJobService service = new ReportJobService(store, objectMapper);
        UUID jobId = UUID.randomUUID();

        CompletableFuture<Object> future = service.runAsync(jobId, tenant,
                () -> {
                    // TenantContext must be visible inside the computation.
                    assertThat(TenantContext.get()).isNotNull();
                    assertThat(TenantContext.get().schemaName()).isEqualTo("tenant_ats");
                    return Map.of("total", 5);
                });

        assertThat(future.get()).isEqualTo(Map.of("total", 5));
        verify(store).markReady(eq(jobId), contains("\"total\":5"));
        // Context cleared on the calling thread after completion.
        assertThat(TenantContext.get()).isNull();
    }

    @Test
    @DisplayName("runAsync — marks the job FAILED and completes exceptionally when computation throws")
    void marksFailedOnException() {
        ReportJobService service = new ReportJobService(store, objectMapper);
        UUID jobId = UUID.randomUUID();

        CompletableFuture<Object> future = service.runAsync(jobId, tenant,
                () -> { throw new IllegalStateException("kaboom"); });

        assertThatThrownBy(future::get).isInstanceOf(ExecutionException.class)
                .hasRootCauseInstanceOf(IllegalStateException.class);
        verify(store).markFailed(eq(jobId), contains("kaboom"));
        assertThat(TenantContext.get()).isNull();
    }
}
