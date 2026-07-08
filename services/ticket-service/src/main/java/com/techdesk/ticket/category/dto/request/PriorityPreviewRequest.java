package com.techdesk.ticket.category.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Dry-run request for predicting a ticket's priority without creating the ticket.
 * The engine evaluates all active rules for the given category and returns a
 * scored breakdown via {@link com.techdesk.ticket.category.dto.response.PriorityPreviewResponse}.
 */
public record PriorityPreviewRequest(

        @NotNull(message = "categoryId is required")
        UUID categoryId,

        @NotBlank(message = "description is required")
        String description,

        /** Reporter's department — used for department-match compound rules. Optional. */
        String reporterDept
) {}
