package com.techdesk.ticket.category.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Request body for adding a priority rule to a category.
 * <p>
 * A rule fires when ALL of the following conditions are true:
 * <ul>
 *   <li>The ticket belongs to this rule's category (implicit — enforced by endpoint path)</li>
 *   <li>At least one keyword (comma-separated) appears in the ticket description (or keywords is blank = wildcard)</li>
 *   <li>The reporter's department matches reporterDept (or reporterDept is null = wildcard)</li>
 * </ul>
 */
public record CreatePriorityRuleRequest(

        /**
         * Comma-separated keywords, e.g. "breach,ransomware,hack".
         * Blank or null means the rule matches any description.
         */
        String keywords,

        /**
         * Department name to match against the ticket reporter's department.
         * Null means the rule applies to all departments.
         */
        String reporterDept,

        @NotBlank(message = "resultPriority is required")
        @Pattern(
                regexp = "LOW|MEDIUM|HIGH|CRITICAL",
                message = "resultPriority must be one of: LOW, MEDIUM, HIGH, CRITICAL"
        )
        String resultPriority,

        @Min(value = 1, message = "weight must be at least 1")
        int weight
) {}
