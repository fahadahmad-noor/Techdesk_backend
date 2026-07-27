package com.techdesk.report.slabreaches;

import java.util.List;

/** SLA breach counts broken down by category, staff, and calendar day. */
public record SlaBreachResponse(
        long totalBreaches,
        List<NamedCount> byCategory,
        List<NamedCount> byStaff,
        List<PeriodCount> byPeriod
) {
    public record NamedCount(String name, long breachCount) {}
    public record PeriodCount(String period, long breachCount) {}
}
