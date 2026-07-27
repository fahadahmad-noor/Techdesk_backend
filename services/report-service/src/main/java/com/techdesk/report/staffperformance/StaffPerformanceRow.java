package com.techdesk.report.staffperformance;

import java.util.UUID;

/** One IT staff member's performance over the reporting window. */
public record StaffPerformanceRow(
        UUID staffId,
        String staffName,
        long resolvedCount,
        double avgResolutionHours,
        double slaComplianceRate,
        double responseComplianceRate
) {}
