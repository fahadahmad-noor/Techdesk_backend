package com.techdesk.ticket.ticket.exception;

/** Thrown when a requested status transition violates the state machine rules. */
public class InvalidStatusTransitionException extends RuntimeException {

    public InvalidStatusTransitionException(String message) {
        super(message);
    }
}
