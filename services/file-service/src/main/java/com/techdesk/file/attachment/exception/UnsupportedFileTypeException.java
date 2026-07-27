package com.techdesk.file.attachment.exception;

// Thrown when an uploaded file's MIME type is not in the allowed whitelist.
public class UnsupportedFileTypeException extends RuntimeException {

    public UnsupportedFileTypeException(String contentType) {
        super("File type not allowed: " + contentType +
              ". Allowed types: image/png, image/jpeg, application/pdf, text/plain.");
    }
}
