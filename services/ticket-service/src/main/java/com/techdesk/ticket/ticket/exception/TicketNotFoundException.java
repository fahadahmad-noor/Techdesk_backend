package com.techdesk.ticket.ticket.exception;

import java.util.UUID;

/** Thrown when a ticket with the given ID does not exist in the current tenant schema. */
public class TicketNotFoundException extends RuntimeException {

    public TicketNotFoundException(UUID id) {
        super("Ticket not found: " + id);
    }
}
