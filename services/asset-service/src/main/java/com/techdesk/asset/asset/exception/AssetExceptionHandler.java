package com.techdesk.asset.asset.exception;

import com.techdesk.common.exception.ErrorResponse;
import com.techdesk.common.exception.GlobalExceptionHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Asset-service exception handler — maps domain exceptions to HTTP statuses. */
@RestControllerAdvice(basePackages = "com.techdesk.asset.asset.controller")
public class AssetExceptionHandler extends GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(AssetExceptionHandler.class);

    @ExceptionHandler(AssetNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(AssetNotFoundException ex) {
        log.warn("Asset not found: {}", ex.getMessage());
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(AssetConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(AssetConflictException ex) {
        log.warn("Asset conflict: {}", ex.getMessage());
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(AssetAlreadyAssignedException.class)
    public ResponseEntity<ErrorResponse> handleAlreadyAssigned(AssetAlreadyAssignedException ex) {
        log.warn("Asset already assigned: {}", ex.getMessage());
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(InvalidAssetStateException.class)
    public ResponseEntity<ErrorResponse> handleInvalidState(InvalidAssetStateException ex) {
        log.warn("Invalid asset state: {}", ex.getMessage());
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }
}
