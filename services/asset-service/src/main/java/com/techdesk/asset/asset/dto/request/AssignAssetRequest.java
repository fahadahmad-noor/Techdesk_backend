package com.techdesk.asset.asset.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

// Request body for assigning an asset.
public record AssignAssetRequest(

        @NotNull(message = "employeeId is required")
        UUID employeeId
) {}
