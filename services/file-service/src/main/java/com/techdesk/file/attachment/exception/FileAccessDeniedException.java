package com.techdesk.file.attachment.exception;

// Thrown when the requester is not authorized to download a specific file.
public class FileAccessDeniedException extends RuntimeException {

    public FileAccessDeniedException() {
        super("You do not have permission to access this file.");
    }
}
