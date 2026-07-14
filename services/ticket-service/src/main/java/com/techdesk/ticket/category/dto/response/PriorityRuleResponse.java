package com.techdesk.ticket.category.dto.response;

import com.techdesk.ticket.category.entity.PriorityRule;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public record PriorityRuleResponse(
        UUID id,
        UUID categoryId,
        List<String> keywords,
        String reporterDept,
        String resultPriority,
        int weight,
        boolean isActive
) {
    public static PriorityRuleResponse from(PriorityRule r) {
        List<String> kws = (r.getKeywords() == null || r.getKeywords().isBlank())
                ? List.of()
                : Arrays.stream(r.getKeywords().split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList();

        return new PriorityRuleResponse(
                r.getId(),
                r.getCategory().getId(),
                kws,
                r.getReporterDept(),
                r.getResultPriority(),
                r.getWeight(),
                r.isActive()
        );
    }
}
