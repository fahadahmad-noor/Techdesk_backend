package com.techdesk.tenant.exception;

import com.techdesk.common.exception.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler extends com.techdesk.common.exception.GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(TenantAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> handleTenantAlreadyExists(TenantAlreadyExistsException ex) {
        log.warn("Tenant creation conflict: {}", ex.getMessage());
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(TenantNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleTenantNotFound(TenantNotFoundException ex) {
        log.warn("Tenant not found: {}", ex.getMessage());
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    // Schema creation is atomic — if this fires, the DB has already been fully rolled back
    @ExceptionHandler(SchemaProvisioningException.class)
    public ResponseEntity<ErrorResponse> handleSchemaProvisioning(SchemaProvisioningException ex) {
        log.error("Schema provisioning failed and was rolled back: {}", ex.getMessage());
        return error(HttpStatus.INTERNAL_SERVER_ERROR,
                "Tenant creation failed during database provisioning. The operation has been fully rolled back.");
    }

    // Safety net for concurrent duplicate requests
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return error(HttpStatus.CONFLICT, "A resource with this identifier already exists.");
    }

    // Catches invalid enum values (e.g. TenantStatus.valueOf() on an unexpected string)
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("Invalid argument: {}", ex.getMessage());
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }
}
