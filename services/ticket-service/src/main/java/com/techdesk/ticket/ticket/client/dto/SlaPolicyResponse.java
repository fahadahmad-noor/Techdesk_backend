package com.techdesk.ticket.ticket.client.dto;

/**
 * Minimal view of an SLA policy as consumed by ticket-service. Only the resolution SLA is
 * needed to stamp {@code sla_due_at} at creation time; other fields are intentionally omitted.
 */
public record SlaPolicyResponse(
        int resolutionTimeHours
) {}
