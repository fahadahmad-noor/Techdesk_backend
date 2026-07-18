package com.techdesk.report.assetutilization;

/** Asset utilization snapshot (soft-deleted assets excluded). */
public record AssetUtilizationResponse(
        long total,
        long assigned,
        long available,
        long underRepair,
        long other,
        double utilizationRate
) {}
