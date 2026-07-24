package com.techdesk.asset.asset.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Request body for creating a tenant-defined asset category.
public record CreateAssetCategoryRequest(

        @NotBlank(message = "Category name is required")
        @Size(max = 50, message = "Category name must not exceed 50 characters")
        @Pattern(
                regexp = "[A-Z0-9_]+",
                message = "Category name must be uppercase letters, digits, and underscores only")
        String name
) {}
