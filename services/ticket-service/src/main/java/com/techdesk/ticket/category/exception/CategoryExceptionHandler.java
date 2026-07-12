package com.techdesk.ticket.category.exception;

import com.techdesk.common.exception.ErrorResponse;
import com.techdesk.common.exception.GlobalExceptionHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Scoped to the category controller package only — an unscoped @RestControllerAdvice would
// apply globally and its inherited generic Exception handler would compete with (and could
// win over, depending on bean registration order) TicketExceptionHandler's more specific
// handlers for exceptions thrown by TicketController.
@RestControllerAdvice(basePackages = "com.techdesk.ticket.category.controller")
public class CategoryExceptionHandler extends GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(CategoryExceptionHandler.class);

    @ExceptionHandler(CategoryAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> handleDuplicate(CategoryAlreadyExistsException ex) {
        log.warn("Duplicate category: {}", ex.getMessage());
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(CategoryNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(CategoryNotFoundException ex) {
        log.warn("Category not found: {}", ex.getMessage());
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(PriorityRuleNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleRuleNotFound(PriorityRuleNotFoundException ex) {
        log.warn("Priority rule not found: {}", ex.getMessage());
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }
}
