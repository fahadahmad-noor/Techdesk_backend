package com.techdesk.file.attachment.repository;

import com.techdesk.file.attachment.entity.FileAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

// File attachment repository scoped to the active tenant schema by Hibernate.
public interface FileAttachmentRepository extends JpaRepository<FileAttachment, UUID> {

    // All attachments for a given parent entity (e.g. all files on a ticket).
    List<FileAttachment> findByParentTypeAndParentId(String parentType, UUID parentId);
}
