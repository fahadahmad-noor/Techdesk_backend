package com.techdesk.file.attachment.exception;

// Thrown when an uploaded file exceeds the 10 MB size limit.
public class FileTooLargeException extends RuntimeException {

    public FileTooLargeException(long sizeBytes) {
        super("File size " + sizeBytes + " bytes exceeds the 10 MB limit.");
    }
}
