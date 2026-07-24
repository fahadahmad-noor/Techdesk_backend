package com.techdesk.asset.asset.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

// Request body for updating an asset with optional fields. Category is validated against
// the tenant's configurable asset_categories list in AssetService, not a hardcoded pattern.
public record UpdateAssetRequest(

        @Size(max = 100, message = "Name must not exceed 100 characters")
        String name,

        @Size(max = 50, message = "Category must not exceed 50 characters")
        String category,

        @Pattern(
                regexp = "AVAILABLE|UNDER_REPAIR|IN_PROCUREMENT|LOST|DAMAGED|RETIRED",
                message = "Status must be a valid non-assignment lifecycle status")
        String status,

        LocalDate purchaseDate,

        LocalDate warrantyExpiry
) {}
