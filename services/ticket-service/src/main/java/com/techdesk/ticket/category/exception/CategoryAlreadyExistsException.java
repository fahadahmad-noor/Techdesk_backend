package com.techdesk.ticket.category.exception;

public class CategoryAlreadyExistsException extends RuntimeException {
    public CategoryAlreadyExistsException(String name) {
        super("Ticket category already exists: " + name);
    }
}
