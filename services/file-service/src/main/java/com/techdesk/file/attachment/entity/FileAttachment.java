package com.techdesk.file.attachment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

// Maps the file_attachments table storing metadata for uploaded files.
@Entity
@Table(name = "file_attachments")
public class FileAttachment {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "parent_type", nullable = false, length = 20)
    private String parentType;

    @Column(name = "parent_id", nullable = false, updatable = false)
    private UUID parentId;

    @Column(name = "uploaded_by")
    private UUID uploadedBy;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "storage_path", nullable = false, length = 500)
    private String storagePath;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    protected FileAttachment() {}

    // Factory method for creating a new attachment record.
    public static FileAttachment create(String parentType, UUID parentId, UUID uploadedBy,
                                        String originalFilename, String storagePath,
                                        String contentType, long sizeBytes) {
        FileAttachment f = new FileAttachment();
        f.id               = UUID.randomUUID();
        f.parentType       = parentType;
        f.parentId         = parentId;
        f.uploadedBy       = uploadedBy;
        f.originalFilename = originalFilename;
        f.storagePath      = storagePath;
        f.contentType      = contentType;
        f.sizeBytes        = sizeBytes;
        f.createdAt        = LocalDateTime.now();
        return f;
    }

    public UUID getId()               { return id; }
    public String getParentType()     { return parentType; }
    public UUID getParentId()         { return parentId; }
    public UUID getUploadedBy()       { return uploadedBy; }
    public String getOriginalFilename() { return originalFilename; }
    public String getStoragePath()    { return storagePath; }
    public String getContentType()    { return contentType; }
    public long getSizeBytes()        { return sizeBytes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
