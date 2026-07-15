-- Phase 5.3: file_attachments table for per-tenant file metadata.
-- Actual bytes live on disk under a tenant-scoped folder managed by LocalDiskFileStorageProvider.
-- parent_type is constrained to the two supported entity types.

CREATE TABLE file_attachments (
    id               UUID         PRIMARY KEY,
    parent_type      VARCHAR(20)  NOT NULL
        CHECK (parent_type IN ('TICKET', 'GADGET_REQUEST')),
    parent_id        UUID         NOT NULL,
    uploaded_by      UUID         REFERENCES users(id) ON DELETE SET NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_path     VARCHAR(500) NOT NULL,
    content_type     VARCHAR(100) NOT NULL,
    size_bytes       BIGINT       NOT NULL,
    created_at       TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_file_attach_parent ON file_attachments(parent_type, parent_id);
