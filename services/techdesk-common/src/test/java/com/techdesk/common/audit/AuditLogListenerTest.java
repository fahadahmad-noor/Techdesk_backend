package com.techdesk.common.audit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuditLogListenerTest {

    @Mock AuditLogWriter writer;

    private AuditEvent sampleEvent() {
        return new AuditEvent("t", UUID.randomUUID(), null, "A", "T",
                UUID.randomUUID(), null, null, null, null, LocalDateTime.now());
    }

    @Test
    void delegatesToWriter() {
        AuditLogListener listener = new AuditLogListener(writer);
        AuditEvent e = sampleEvent();
        listener.onAuditEvent(e);
        verify(writer).write(e);
    }

    @Test
    void swallowsWriterExceptionsSoBusinessFlowIsNeverBroken() {
        AuditLogListener listener = new AuditLogListener(writer);
        doThrow(new RuntimeException("db down")).when(writer).write(org.mockito.ArgumentMatchers.any());
        assertThatCode(() -> listener.onAuditEvent(sampleEvent())).doesNotThrowAnyException();
    }
}
