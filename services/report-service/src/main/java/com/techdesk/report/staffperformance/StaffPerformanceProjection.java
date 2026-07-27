package com.techdesk.report.staffperformance;

/**
 * Native-query projection for per-staff aggregates. Spring Data maps the SELECT aliases to these
 * getters by name. staffId is selected as text so the UUID maps cleanly across JDBC drivers.
 */
public interface StaffPerformanceProjection {
    String getStaffId();
    long getResolvedCount();
    Double getAvgResolutionSeconds();
    long getCompliantResolvedCount();
    long getResponseCompliantCount();
    long getResponseEligibleCount();
}
