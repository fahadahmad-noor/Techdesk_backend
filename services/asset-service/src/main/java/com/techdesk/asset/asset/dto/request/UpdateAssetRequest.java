package com.techdesk.asset.asset.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request body for PATCH /api/assets/{id}. All fields optional — only non-null values are
 * applied. {@code status} allows admin lifecycle moves (e.g. UNDER_REPAIR, LOST); the
 * ASSIGNED/AVAILABLE transitions go through the dedicated assign/return endpoints.
 */
public record UpdateAssetRequest(

        @Size(max = 100, message = "Name must not exceed 100 characters")
        String name,

        @Pattern(
                regexp = "LAPTOP|MONITOR|KEYBOARD|MOUSE|HEADPHONES|PRINTER|ROUTER|OTHER",
                message = "Category must be a valid asset category")
        String category,

        @Pattern(
                regexp = "AVAILABLE|UNDER_REPAIR|IN_PROCUREMENT|LOST|DAMAGED|RETIRED",
                message = "Status must be a valid non-assignment lifecycle status")
        String status,

        LocalDate purchaseDate,

        LocalDate warrantyExpiry
) {}
