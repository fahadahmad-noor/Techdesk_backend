package com.techdesk.gadget.request.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Request body for creating a new gadget request.
public record CreateGadgetRequest(

        @NotBlank(message = "gadgetType is required")
        @Size(max = 50, message = "gadgetType must be at most 50 characters")
        String gadgetType,

        @NotBlank(message = "reason is required")
        @Size(max = 2000, message = "reason must be at most 2000 characters")
        String reason
) {}
