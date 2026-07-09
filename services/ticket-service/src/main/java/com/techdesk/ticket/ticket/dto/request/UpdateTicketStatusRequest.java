package com.techdesk.ticket.ticket.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Request body for PATCH /api/tickets/{id}/status. */
public record UpdateTicketStatusRequest(

        @NotBlank(message = "New status must not be blank")
        String newStatus,

        /** Current version echoed from the loaded Ticket */
        @NotNull(message = "Version is required for optimistic locking")
        Long version
) {}
