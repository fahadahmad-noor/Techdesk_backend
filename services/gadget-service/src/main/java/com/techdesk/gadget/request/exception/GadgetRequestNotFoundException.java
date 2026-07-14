package com.techdesk.gadget.request.exception;

// Thrown when a gadget request is not found by ID. Maps to HTTP 404.
public class GadgetRequestNotFoundException extends RuntimeException {
    public GadgetRequestNotFoundException(String message) {
        super(message);
    }
}
