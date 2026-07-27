package com.techdesk.file.attachment.storage;

import org.springframework.core.io.Resource;

// Strategy interface for file storage — allows swapping local disk for MinIO/S3 with zero service changes.
public interface FileStorageProvider {

    // Stores content and returns an opaque storage path (never exposed to clients).
    String store(byte[] content, String originalFilename, String tenantSchema);

    // Loads a file as a streamable Resource for download.
    Resource load(String storagePath);

    // Deletes a stored file from the backing storage.
    void delete(String storagePath);
}
