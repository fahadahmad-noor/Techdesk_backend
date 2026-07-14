package com.techdesk.ticket.category.exception;

import java.util.UUID;

public class CategoryNotFoundException extends RuntimeException {
    public CategoryNotFoundException(UUID id) {
        super("Ticket category not found: " + id);
    }
}
