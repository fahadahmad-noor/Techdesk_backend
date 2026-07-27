package com.techdesk.audit.common;

import com.techdesk.common.exception.ErrorResponse;
import com.techdesk.common.exception.GlobalExceptionHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// audit-service exception handler; inherits validation/access-denied/generic handling from the base.
@RestControllerAdvice(basePackages = "com.techdesk.audit")
public class AuditExceptionHandler extends GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(AuditExceptionHandler.class);

    @ExceptionHandler(InvalidDateRangeException.class)
    public ResponseEntity<ErrorResponse> handleBadRange(InvalidDateRangeException ex) {
        log.warn("Invalid audit query date range: {}", ex.getMessage());
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }
}
