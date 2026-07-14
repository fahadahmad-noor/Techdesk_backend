package com.techdesk.ticket.ticket.exception;

import com.techdesk.common.exception.ErrorResponse;
import com.techdesk.common.exception.GlobalExceptionHandler;

import com.techdesk.ticket.ticket.repository.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

// Ticket-service exception handler.
@RestControllerAdvice(basePackages = "com.techdesk.ticket.ticket.controller")
public class TicketExceptionHandler extends GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TicketExceptionHandler.class);

    // Injected as Optional so the @WebMvcTest slice can load without mocking the repository.
    private final java.util.Optional<TicketRepository> ticketRepository;

    public TicketExceptionHandler(java.util.Optional<TicketRepository> ticketRepository) {
        this.ticketRepository = ticketRepository;
    }

    @ExceptionHandler(TicketNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(TicketNotFoundException ex) {
        log.warn("Ticket not found: {}", ex.getMessage());
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidTransition(InvalidStatusTransitionException ex) {
        log.warn("Invalid status transition: {}", ex.getMessage());
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
    }

    @ExceptionHandler(InternalCommentForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleForbiddenComment(InternalCommentForbiddenException ex) {
        log.warn("Internal comment forbidden: {}", ex.getMessage());
        return error(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    // Converts Hibernate's optimistic-lock failure into a 409 Conflict with the current ticket state.
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> handleOptimisticLock(
            ObjectOptimisticLockingFailureException ex) {

        log.warn("Optimistic lock failure on ticket: {}", ex.getMessage());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status",  HttpStatus.CONFLICT.value());
        body.put("error",   "Concurrent Modification");
        body.put("message", "This ticket was modified by another request. " +
                            "Please reload the ticket and retry with the current version.");

        // Attempt to reload the current ticket state so the client can retry immediately
        try {
            UUID ticketId = extractTicketId(ex);
            if (ticketId != null) {
                ticketRepository.flatMap(repo -> repo.findById(ticketId)).ifPresent(ticket -> {
                    body.put("currentStatus",  ticket.getStatus());
                    body.put("currentVersion", ticket.getVersion());
                });
            }
        } catch (Exception ignored) {
            // Reload is best-effort
        }

        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    // Extracts the entity ID from the optimistic-lock exception if it was stored as a UUID.
    private UUID extractTicketId(ObjectOptimisticLockingFailureException ex) {
        try {
            Object identifier = ex.getIdentifier();
            if (identifier instanceof UUID uuid) return uuid;
            if (identifier instanceof String str) return UUID.fromString(str);
        } catch (Exception ignored) {}
        return null;
    }
}
