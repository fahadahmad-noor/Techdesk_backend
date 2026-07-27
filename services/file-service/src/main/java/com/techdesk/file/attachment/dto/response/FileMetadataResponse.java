package com.techdesk.file.attachment.dto.response;

import com.techdesk.file.attachment.entity.FileAttachment;

import java.time.LocalDateTime;
import java.util.UUID;

// Metadata returned after a successful upload or for a download request.
public record FileMetadataResponse(
        UUID id,
        String parentType,
        UUID parentId,
        UUID uploadedBy,
        String originalFilename,
        String contentType,
        long sizeBytes,
        LocalDateTime createdAt
) {
    public static FileMetadataResponse from(FileAttachment f) {
        return new FileMetadataResponse(
                f.getId(),
                f.getParentType(),
                f.getParentId(),
                f.getUploadedBy(),
                f.getOriginalFilename(),
                f.getContentType(),
                f.getSizeBytes(),
                f.getCreatedAt()
        );
    }
}
