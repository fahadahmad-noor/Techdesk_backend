package com.techdesk.report.categorybreakdown;

import java.util.List;
import java.util.UUID;

/** Ticket volume by category, plus the top 3 recurring categories. */
public record CategoryBreakdownResponse(
        List<CategoryCount> categories,
        List<CategoryCount> top3
) {
    public record CategoryCount(UUID categoryId, String categoryName, long count) {}
}
