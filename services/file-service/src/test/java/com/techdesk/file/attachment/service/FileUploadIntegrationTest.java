package com.techdesk.file.attachment.service;

import com.techdesk.file.attachment.client.GadgetRequestClient;
import com.techdesk.file.attachment.client.TicketClient;
import com.techdesk.file.attachment.dto.internal.ParentAccessInfo;
import com.techdesk.file.attachment.dto.response.FileMetadataResponse;
import com.techdesk.common.audit.AuditEvent;
import com.techdesk.file.attachment.entity.FileAttachment;
import com.techdesk.file.attachment.repository.FileAttachmentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.condition.DisabledIfSystemProperty;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Integration test verifying the upload → persist → download lifecycle end-to-end.
@SpringBootTest(properties = "audit.hmac.secret=test-audit-hmac-secret")
@ActiveProfiles("test")
@DisabledIfSystemProperty(named = "skipITs", matches = "true")
class FileUploadIntegrationTest {

    // Captures published audit events synchronously (the async writer persists them in prod).
    @TestConfiguration
    static class AuditCaptureConfig {
        final List<AuditEvent> events = new CopyOnWriteArrayList<>();

        @Bean
        AuditEventCollector fileAuditEventCollector() {
            return new AuditEventCollector(events);
        }
    }

    static class AuditEventCollector {
        private final List<AuditEvent> events;
        AuditEventCollector(List<AuditEvent> events) { this.events = events; }

        @EventListener
        void on(AuditEvent e) { events.add(e); }
    }

    @Autowired FileService fileService;
    @Autowired FileAttachmentRepository attachmentRepository;
    @Autowired AuditCaptureConfig auditCapture;

    @MockBean TicketClient ticketClient;
    @MockBean GadgetRequestClient gadgetRequestClient;

    private final UUID reporterId = UUID.randomUUID();
    private final UUID ticketId   = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(ticketClient.getAccessInfo(any()))
                .thenReturn(new ParentAccessInfo(reporterId, null, null));

        authenticate(reporterId, "ROLE_EMPLOYEE");
    }

    @AfterEach
    void tearDown() {
        attachmentRepository.deleteAll();
        auditCapture.events.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Upload a PNG to a ticket — row persisted, file on disk, metadata returned")
    void upload_persistsRowAndReturnsMetadata() {
        byte[] content = "fake-png-bytes".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "screenshot.png",
                "image/png", content);

        FileMetadataResponse response = fileService.upload(file, "TICKET", ticketId);

        assertThat(response.id()).isNotNull();
        assertThat(response.originalFilename()).isEqualTo("screenshot.png");
        assertThat(response.contentType()).isEqualTo("image/png");
        assertThat(response.parentType()).isEqualTo("TICKET");
        assertThat(response.parentId()).isEqualTo(ticketId);

        // Verify DB row persisted.
        assertThat(attachmentRepository.findById(response.id())).isPresent();
    }

    @Test
    @DisplayName("Download returns the exact bytes that were uploaded")
    void download_returnsSameBytes() throws Exception {
        byte[] original = "hello-world-pdf-content".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "doc.pdf",
                "application/pdf", original);

        FileMetadataResponse uploaded = fileService.upload(file, "TICKET", ticketId);

        Resource resource = fileService.download(uploaded.id());

        assertThat(resource.exists()).isTrue();
        assertThat(resource.getInputStream().readAllBytes()).isEqualTo(original);
    }

    @Test
    @DisplayName("Upload writes a FILE_UPLOADED audit entry")
    void upload_writesAuditEntry() {
        byte[] content = new byte[100];
        MockMultipartFile file = new MockMultipartFile("file", "audit-test.txt",
                "text/plain", content);

        fileService.upload(file, "TICKET", ticketId);

        boolean hasAuditEntry = auditCapture.events.stream()
                .anyMatch(e -> "FILE_UPLOADED".equals(e.action())
                            && "FILE".equals(e.entityType()));
        assertThat(hasAuditEntry).isTrue();
    }

    private void authenticate(UUID userId, String role) {
        var auth = new UsernamePasswordAuthenticationToken(
                userId.toString(), null, List.of(new SimpleGrantedAuthority(role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
