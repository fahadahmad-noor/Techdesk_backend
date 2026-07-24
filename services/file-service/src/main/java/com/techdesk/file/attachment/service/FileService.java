package com.techdesk.file.attachment.service;

import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.file.attachment.client.GadgetRequestClient;
import com.techdesk.file.attachment.client.TicketClient;
import com.techdesk.file.attachment.dto.response.FileMetadataResponse;
import com.techdesk.file.attachment.entity.FileAttachment;
import com.techdesk.file.attachment.exception.FileNotFoundException;
import com.techdesk.file.attachment.exception.FileTooLargeException;
import com.techdesk.file.attachment.exception.UnsupportedFileTypeException;
import com.techdesk.file.attachment.repository.FileAttachmentRepository;
import com.techdesk.file.attachment.storage.FileStorageProvider;
import com.techdesk.file.audit.AuditLogService;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

// Orchestrates file upload and download including validation, storage, and audit.
@Service
@Transactional
public class FileService {

    private static final Logger log = LoggerFactory.getLogger(FileService.class);
    private static final String ENTITY_TYPE = "FILE";
    private static final long MAX_SIZE_BYTES = 10L * 1024 * 1024; // 10 MB
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/png", "image/jpeg", "application/pdf", "text/plain"
    );

    private final FileAttachmentRepository attachmentRepository;
    private final FileStorageProvider storageProvider;
    private final FileAccessGuard accessGuard;
    private final AuditLogService auditLogService;
    private final TicketClient ticketClient;
    private final GadgetRequestClient gadgetRequestClient;

    public FileService(FileAttachmentRepository attachmentRepository,
                       FileStorageProvider storageProvider,
                       FileAccessGuard accessGuard,
                       AuditLogService auditLogService,
                       TicketClient ticketClient,
                       GadgetRequestClient gadgetRequestClient) {
        this.attachmentRepository = attachmentRepository;
        this.storageProvider      = storageProvider;
        this.accessGuard          = accessGuard;
        this.auditLogService      = auditLogService;
        this.ticketClient         = ticketClient;
        this.gadgetRequestClient  = gadgetRequestClient;
    }

    public FileMetadataResponse upload(MultipartFile file, String parentType, UUID parentId) {
        // Validate size.
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new FileTooLargeException(file.getSize());
        }

        // Validate MIME type against whitelist.
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new UnsupportedFileTypeException(contentType);
        }

        // Validate parent exists and is visible in this tenant.
        validateParentExists(parentType, parentId);

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new RuntimeException("Failed to read uploaded file bytes.", ex);
        }

        String tenantSchema = currentTenantSchema();
        String storagePath = storageProvider.store(bytes, file.getOriginalFilename(), tenantSchema);

        FileAttachment attachment = FileAttachment.create(
                parentType, parentId, currentUserId(),
                file.getOriginalFilename(), storagePath, contentType, file.getSize()
        );
        FileAttachment saved = attachmentRepository.save(attachment);

        auditLogService.record("FILE_UPLOADED", ENTITY_TYPE, saved.getId(),
                null, "parentType=" + parentType + ",parentId=" + parentId);

        log.info("File uploaded id={} parentType={} parentId={} size={}",
                saved.getId(), parentType, parentId, file.getSize());
        return FileMetadataResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Resource download(UUID fileId) {
        FileAttachment attachment = attachmentRepository.findById(fileId)
                .orElseThrow(() -> new FileNotFoundException(fileId));

        accessGuard.assertCanRead(attachment, currentUserId());

        auditLogService.record("FILE_DOWNLOADED", ENTITY_TYPE, fileId);

        return storageProvider.load(attachment.getStoragePath());
    }

    @Transactional(readOnly = true)
    public FileAttachment getMetadata(UUID fileId) {
        return attachmentRepository.findById(fileId)
                .orElseThrow(() -> new FileNotFoundException(fileId));
    }

    // Lists every attachment on a ticket/gadget request. One parent-level access check covers
    // the whole list (all rows share the same parentType/parentId), rather than one per file.
    @Transactional(readOnly = true)
    public java.util.List<FileMetadataResponse> listByParent(String parentType, UUID parentId) {
        accessGuard.assertCanReadParent(parentType, parentId, currentUserId());
        return attachmentRepository.findByParentTypeAndParentId(parentType, parentId).stream()
                .map(FileMetadataResponse::from)
                .toList();
    }

    // Verifies parent entity exists in this tenant's context — 404 if not.
    private void validateParentExists(String parentType, UUID parentId) {
        try {
            switch (parentType) {
                case "TICKET"         -> ticketClient.getAccessInfo(parentId);
                case "GADGET_REQUEST" -> gadgetRequestClient.getAccessInfo(parentId);
                default -> throw new IllegalArgumentException("Unknown parentType: " + parentType);
            }
        } catch (FeignException.NotFound ex) {
            throw new FileNotFoundException(parentId);
        }
    }

    private String currentTenantSchema() {
        TenantContext.TenantInfo info = TenantContext.get();
        return info != null ? info.schemaName() : "public";
    }

    private UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) return null;
        try {
            return UUID.fromString(auth.getPrincipal().toString());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
