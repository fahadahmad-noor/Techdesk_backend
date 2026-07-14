package com.techdesk.gadget.request.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Request body for rejecting a gadget request with a mandatory reason.
public record RejectGadgetRequest(

        @NotBlank(message = "reason is required — rejections must be justified")
        @Size(max = 2000, message = "reason must be at most 2000 characters")
        String reason
) {}
