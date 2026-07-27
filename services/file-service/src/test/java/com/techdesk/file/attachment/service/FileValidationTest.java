package com.techdesk.file.attachment.service;

import com.techdesk.file.attachment.client.GadgetRequestClient;
import com.techdesk.file.attachment.client.TicketClient;
import com.techdesk.file.attachment.exception.FileTooLargeException;
import com.techdesk.file.attachment.exception.UnsupportedFileTypeException;
import com.techdesk.file.attachment.repository.FileAttachmentRepository;
import com.techdesk.file.attachment.storage.FileStorageProvider;
import com.techdesk.file.audit.AuditLogService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class FileValidationTest {

    @Mock FileAttachmentRepository attachmentRepository;
    @Mock FileStorageProvider storageProvider;
    @Mock FileAccessGuard accessGuard;
    @Mock AuditLogService auditLogService;
    @Mock TicketClient ticketClient;
    @Mock GadgetRequestClient gadgetRequestClient;

    @InjectMocks FileService fileService;

    @Test
    @DisplayName("File over 10 MB throws FileTooLargeException")
    void fileTooLarge_throws() {
        byte[] oversized = new byte[10 * 1024 * 1024 + 1];
        MockMultipartFile file = new MockMultipartFile("file", "big.pdf",
                "application/pdf", oversized);

        assertThatThrownBy(() -> fileService.upload(file, "TICKET", java.util.UUID.randomUUID()))
                .isInstanceOf(FileTooLargeException.class);
    }

    @Test
    @DisplayName("Disallowed MIME type (application/zip) throws UnsupportedFileTypeException")
    void disallowedMime_throws() {
        MockMultipartFile file = new MockMultipartFile("file", "archive.zip",
                "application/zip", new byte[100]);

        assertThatThrownBy(() -> fileService.upload(file, "TICKET", java.util.UUID.randomUUID()))
                .isInstanceOf(UnsupportedFileTypeException.class);
    }

    @Test
    @DisplayName("Null content type throws UnsupportedFileTypeException")
    void nullMime_throws() {
        MockMultipartFile file = new MockMultipartFile("file", "unknown",
                null, new byte[100]);

        assertThatThrownBy(() -> fileService.upload(file, "TICKET", java.util.UUID.randomUUID()))
                .isInstanceOf(UnsupportedFileTypeException.class);
    }
}
