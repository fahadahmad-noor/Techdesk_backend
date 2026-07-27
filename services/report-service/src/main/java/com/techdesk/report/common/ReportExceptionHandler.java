package com.techdesk.report.common;

import com.techdesk.common.exception.ErrorResponse;
import com.techdesk.common.exception.GlobalExceptionHandler;
import com.techdesk.report.jobs.exception.ReportJobNotFoundException;
import com.techdesk.report.jobs.exception.ReportJobNotReadyException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// report-service exception handler mapping domain exceptions to HTTP statuses.
@RestControllerAdvice(basePackages = "com.techdesk.report")
public class ReportExceptionHandler extends GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ReportExceptionHandler.class);

    @ExceptionHandler(ReportJobNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleJobNotFound(ReportJobNotFoundException ex) {
        log.warn("Report job not found: {}", ex.getMessage());
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(ReportJobNotReadyException.class)
    public ResponseEntity<ErrorResponse> handleNotReady(ReportJobNotReadyException ex) {
        log.debug("Report job not ready: {}", ex.getMessage());
        // 409 Conflict — the resource exists but isn't in a downloadable state yet.
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(InvalidDateRangeException.class)
    public ResponseEntity<ErrorResponse> handleBadRange(InvalidDateRangeException ex) {
        log.warn("Invalid date range: {}", ex.getMessage());
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }
}
