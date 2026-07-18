package com.techdesk.sla.policy.dto;

import com.techdesk.sla.policy.entity.SlaPolicy;

import java.util.UUID;

/** Response view of an SLA policy. */
public record SlaPolicyResponse(
        UUID id,
        UUID categoryId,
        String priority,
        int responseTimeHours,
        int resolutionTimeHours
) {
    public static SlaPolicyResponse from(SlaPolicy p) {
        return new SlaPolicyResponse(
                p.getId(),
                p.getCategoryId(),
                p.getPriority(),
                p.getResponseTimeHours(),
                p.getResolutionTimeHours()
        );
    }
}
