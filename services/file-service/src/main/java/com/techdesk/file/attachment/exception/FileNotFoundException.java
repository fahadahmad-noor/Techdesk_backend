package com.techdesk.file.attachment.exception;

import java.util.UUID;

// Thrown when a file (or its parent entity) is not found.
public class FileNotFoundException extends RuntimeException {

    public FileNotFoundException(UUID fileId) {
        super(fileId != null ? "File not found: " + fileId : "File not found.");
    }
}
