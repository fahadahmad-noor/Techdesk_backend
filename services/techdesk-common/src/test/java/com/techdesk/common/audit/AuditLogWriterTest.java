package com.techdesk.common.audit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;

import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuditLogWriterTest {

    @Mock JdbcTemplate jdbcTemplate;

    @Test
    void write_bindsAllColumnsIncludingComputedSignature() throws Exception {
        AuditSignatureService sig = new AuditSignatureService("writer-test-secret");
        AuditLogWriter writer = new AuditLogWriter(jdbcTemplate, sig);

        LocalDateTime ts = LocalDateTime.of(2026, 7, 18, 9, 0, 0, 500_000_000);
        UUID entityId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        AuditEvent event = new AuditEvent("tenant_x", actorId, null, "ASSET_CREATED",
                "ASSET", entityId, null, "{\"name\":\"Laptop\"}", "1.2.3.4", "JUnit", ts);

        writer.write(event);

        // Capture the SQL + the PreparedStatementSetter and drive it against a mock PS.
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<PreparedStatementSetter> setter = ArgumentCaptor.forClass(PreparedStatementSetter.class);
        verify(jdbcTemplate).update(sql.capture(), setter.capture());

        assertThat(sql.getValue()).contains("INSERT INTO public.audit_logs");

        PreparedStatement ps = org.mockito.Mockito.mock(PreparedStatement.class);
        setter.getValue().setValues(ps);

        // Signature (param 10) must be the exact HMAC of the event.
        String expectedSig = sig.sign(event);
        verify(ps).setString(eq(10), eq(expectedSig));
        verify(ps).setString(eq(2), eq("tenant_x"));
        verify(ps).setString(eq(5), eq("ASSET_CREATED"));
        verify(ps).setString(eq(6), eq("ASSET"));
        verify(ps).setString(eq(9), eq("{\"name\":\"Laptop\"}"));  // new_value bound as string
    }
}
