package com.techdesk.gadget.request.exception;

import com.techdesk.common.exception.ErrorResponse;
import com.techdesk.common.exception.GlobalExceptionHandler;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Gadget-service exception handler mapping domain exceptions to HTTP statuses.
@RestControllerAdvice(basePackages = "com.techdesk.gadget.request.controller")
public class GadgetExceptionHandler extends GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GadgetExceptionHandler.class);

    @ExceptionHandler(GadgetRequestNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(GadgetRequestNotFoundException ex) {
        log.warn("Gadget request not found: {}", ex.getMessage());
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(InvalidGadgetStateException.class)
    public ResponseEntity<ErrorResponse> handleInvalidState(InvalidGadgetStateException ex) {
        log.warn("Invalid gadget state transition: {}", ex.getMessage());
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(ApprovalRuleNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleMissingRule(ApprovalRuleNotFoundException ex) {
        log.warn("Approval rule not configured: {}", ex.getMessage());
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
    }

    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErrorResponse> handleFeignError(FeignException ex) {
        log.error("Downstream service error: status={} message={}", ex.status(), ex.getMessage());
        return error(HttpStatus.BAD_GATEWAY,
                "A downstream service is unavailable. Please try again later.");
    }
}
