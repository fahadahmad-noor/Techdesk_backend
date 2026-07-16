package com.techdesk.ticket.category.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for creating a new ticket category.
 * Categories are tenant-scoped and configured by COMPANY_ADMIN.
 */
public record CreateCategoryRequest(
        @NotBlank(message = "Category name is required")
        @Size(max = 100, message = "Category name must not exceed 100 characters")
        String name,

        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description,

        /** Optional — matches {@code staff_skills.skill} for the auto-assignment engine's skillMatchScore. */
        @Size(max = 50, message = "Required skill must not exceed 50 characters")
        String requiredSkill
) {}
