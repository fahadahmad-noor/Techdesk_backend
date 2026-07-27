package com.techdesk.audit.auditlog.service;

import com.techdesk.audit.auditlog.dto.VerificationResponse;
import com.techdesk.audit.auditlog.entity.AuditLog;
import com.techdesk.audit.auditlog.repository.AuditLogRepository;
import com.techdesk.audit.common.DateRange;
import com.techdesk.common.audit.AuditSignatureService;
import com.techdesk.common.multitenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditQueryServiceTest {

    private static final String TENANT = "tenant_acme";
    private static final String SECRET = "audit-query-test-secret";

    @Mock AuditLogRepository repository;

    private final AuditSignatureService signatureService = new AuditSignatureService(SECRET);
    private AuditQueryService service;

    @BeforeEach
    void setUp() {
        service = new AuditQueryService(repository, signatureService);
        TenantContext.set(new TenantContext.TenantInfo(TENANT, TENANT));
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    // Builds a persisted-looking AuditLog whose stored signature is genuinely valid for its fields.
    private AuditLog signedRow(String action, UUID entityId, String newValue, LocalDateTime ts) {
        AuditLog a = instantiate();
        ReflectionTestUtils.setField(a, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(a, "tenantId", TENANT);
        ReflectionTestUtils.setField(a, "action", action);
        ReflectionTestUtils.setField(a, "entityType", "TICKET");
        ReflectionTestUtils.setField(a, "entityId", entityId);
        ReflectionTestUtils.setField(a, "newValue", newValue);
        ReflectionTestUtils.setField(a, "timestamp", ts);
        String sig = signatureService.sign(TENANT, null, action, "TICKET", entityId, null, newValue, ts);
        ReflectionTestUtils.setField(a, "signature", sig);
        return a;
    }

    // The entity's no-arg constructor is protected (JPA); instantiate it reflectively for tests.
    private AuditLog instantiate() {
        try {
            var ctor = AuditLog.class.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void list_alwaysScopesToCallerTenant() {
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.search(eq(TENANT), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        service.list("TICKET", null, DateRange.of(null, null), pageable);

        ArgumentCaptor<String> tenant = ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(repository).search(tenant.capture(), eq("TICKET"),
                any(), any(), any(), eq(pageable));
        assertThat(tenant.getValue()).isEqualTo(TENANT);
    }

    @Test
    void verify_flagsExactlyTheTamperedRows() {
        LocalDateTime ts = LocalDateTime.of(2026, 7, 18, 12, 0, 0);
        AuditLog good1 = signedRow("TICKET_CREATED", UUID.randomUUID(), "{\"s\":\"OPEN\"}", ts);
        AuditLog good2 = signedRow("TICKET_CLOSED", UUID.randomUUID(), "{\"s\":\"CLOSED\"}", ts);

        // Tamper good2's stored value after signing — the recomputed HMAC will no longer match.
        AuditLog tampered = good2;
        ReflectionTestUtils.setField(tampered, "newValue", "{\"s\":\"HACKED\"}");
        UUID tamperedId = tampered.getId();

        when(repository.findForVerification(eq(TENANT), any(), any()))
                .thenReturn(List.of(good1, tampered));

        VerificationResponse resp = service.verify(DateRange.of(LocalDate.now(), LocalDate.now()));

        assertThat(resp.totalChecked()).isEqualTo(2);
        assertThat(resp.tamperedCount()).isEqualTo(1);
        assertThat(resp.tamperedRecordIds()).containsExactly(tamperedId);
    }

    @Test
    void verify_cleanWindowReportsZeroTampered() {
        LocalDateTime ts = LocalDateTime.of(2026, 7, 18, 12, 0, 0);
        when(repository.findForVerification(eq(TENANT), any(), any()))
                .thenReturn(List.of(
                        signedRow("A", UUID.randomUUID(), "{\"s\":\"1\"}", ts),
                        signedRow("B", UUID.randomUUID(), "{\"s\":\"2\"}", ts)));

        VerificationResponse resp = service.verify(DateRange.of(LocalDate.now(), LocalDate.now()));

        assertThat(resp.totalChecked()).isEqualTo(2);
        assertThat(resp.tamperedCount()).isZero();
        assertThat(resp.tamperedRecordIds()).isEmpty();
    }
}
