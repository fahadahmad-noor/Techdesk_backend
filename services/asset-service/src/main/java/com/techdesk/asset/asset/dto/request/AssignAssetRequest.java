package com.techdesk.asset.asset.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Request body for PATCH /api/assets/{id}/assign. */
public record AssignAssetRequest(

        @NotNull(message = "employeeId is required")
        UUID employeeId
) {}
