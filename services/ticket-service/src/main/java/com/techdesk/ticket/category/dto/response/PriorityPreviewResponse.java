package com.techdesk.ticket.category.dto.response;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Result of the priority engine dry-run.
 *
 * <p>{@code scoreBuckets} shows how much weight each priority level accumulated,
 * giving callers full transparency into the scoring decision.
 *
 * <p>{@code conflictDetected} is {@code true} when the top two priority buckets
 * differ by ≤ the configured threshold — indicating an ambiguous rule match that
 * was logged to the audit trail.
 */
public record PriorityPreviewResponse(
        String predictedPriority,
        Map<String, Integer> scoreBuckets,
        boolean conflictDetected,
        List<UUID> matchedRuleIds,
        String defaultReason
) {}
