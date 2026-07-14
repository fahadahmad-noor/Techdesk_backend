package com.techdesk.gadget.request.exception;

// Thrown when a state transition violates the state machine. Maps to HTTP 409.
public class InvalidGadgetStateException extends RuntimeException {
    public InvalidGadgetStateException(String message) {
        super(message);
    }
}
