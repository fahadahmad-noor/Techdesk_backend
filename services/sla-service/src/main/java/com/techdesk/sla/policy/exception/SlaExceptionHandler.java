package com.techdesk.sla.policy.exception;

import com.techdesk.common.exception.ErrorResponse;
import com.techdesk.common.exception.GlobalExceptionHandler;
import com.techdesk.sla.workinghours.exception.HolidayNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// SLA-service exception handler mapping domain exceptions to HTTP statuses.
@RestControllerAdvice(basePackages = "com.techdesk.sla")
public class SlaExceptionHandler extends GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(SlaExceptionHandler.class);

    @ExceptionHandler(SlaPolicyNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(SlaPolicyNotFoundException ex) {
        log.warn("SLA policy not found: {}", ex.getMessage());
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(HolidayNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleHolidayNotFound(HolidayNotFoundException ex) {
        log.warn("Holiday not found: {}", ex.getMessage());
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }
}
