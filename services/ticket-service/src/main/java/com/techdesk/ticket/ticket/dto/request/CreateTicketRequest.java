package com.techdesk.ticket.ticket.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Request body for POST /api/tickets. */
public record CreateTicketRequest(

        @NotBlank(message = "Title must not be blank")
        @Size(max = 200, message = "Title must not exceed 200 characters")
        String title,

        @NotBlank(message = "Description must not be blank")
        String description,

        @NotNull(message = "Category ID is required")
        UUID categoryId,

        /** Optional */
        String reporterDept
) {}
