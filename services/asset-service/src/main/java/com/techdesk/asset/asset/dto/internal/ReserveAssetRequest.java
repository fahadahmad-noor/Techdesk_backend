package com.techdesk.asset.asset.dto.internal;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Internal request from gadget-service to reserve (assign) an asset to an employee. */
public record ReserveAssetRequest(

        @NotNull(message = "employeeId is required")
        UUID employeeId
) {}
