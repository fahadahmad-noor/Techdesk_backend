package com.techdesk.sla.policy.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

/** Request payload for creating or updating an SLA policy (upsert by category + priority). */
public record SlaPolicyRequest(
        @NotNull UUID categoryId,
        @NotBlank
        @Pattern(regexp = "LOW|MEDIUM|HIGH|CRITICAL",
                 message = "priority must be one of LOW, MEDIUM, HIGH, CRITICAL")
        String priority,
        @Min(value = 1, message = "responseTimeHours must be at least 1")
        int responseTimeHours,
        @Min(value = 1, message = "resolutionTimeHours must be at least 1")
        int resolutionTimeHours
) {}
