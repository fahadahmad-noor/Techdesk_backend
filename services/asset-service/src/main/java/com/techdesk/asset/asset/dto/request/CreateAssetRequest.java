package com.techdesk.asset.asset.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

// Request body for creating a new asset. Category is free text here — it's validated
// against the tenant's configurable asset_categories list in AssetService, not a
// hardcoded pattern, so admins can add their own categories without a code change.
public record CreateAssetRequest(

        @NotBlank(message = "Asset tag must not be blank")
        @Size(max = 50, message = "Asset tag must not exceed 50 characters")
        String assetTag,

        @NotBlank(message = "Name must not be blank")
        @Size(max = 100, message = "Name must not exceed 100 characters")
        String name,

        @NotBlank(message = "Category is required")
        @Size(max = 50, message = "Category must not exceed 50 characters")
        String category,

        LocalDate purchaseDate,

        LocalDate warrantyExpiry
) {}
