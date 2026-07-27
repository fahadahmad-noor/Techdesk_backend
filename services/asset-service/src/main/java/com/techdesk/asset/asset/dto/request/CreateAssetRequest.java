package com.techdesk.asset.asset.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

// Request body for creating a new asset.
public record CreateAssetRequest(

        @NotBlank(message = "Asset tag must not be blank")
        @Size(max = 50, message = "Asset tag must not exceed 50 characters")
        String assetTag,

        @NotBlank(message = "Name must not be blank")
        @Size(max = 100, message = "Name must not exceed 100 characters")
        String name,

        @NotBlank(message = "Category is required")
        @Pattern(
                regexp = "LAPTOP|MONITOR|KEYBOARD|MOUSE|HEADPHONES|PRINTER|ROUTER|OTHER",
                message = "Category must be one of: LAPTOP, MONITOR, KEYBOARD, MOUSE, HEADPHONES, PRINTER, ROUTER, OTHER")
        String category,

        LocalDate purchaseDate,

        LocalDate warrantyExpiry
) {}
