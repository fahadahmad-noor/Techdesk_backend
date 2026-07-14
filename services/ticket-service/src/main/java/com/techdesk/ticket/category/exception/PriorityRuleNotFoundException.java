package com.techdesk.ticket.category.exception;

import java.util.UUID;

public class PriorityRuleNotFoundException extends RuntimeException {
    public PriorityRuleNotFoundException(UUID id) {
        super("Priority rule not found: " + id);
    }
}
