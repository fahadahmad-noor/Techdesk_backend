package com.techdesk.report.assetutilization;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Builds the asset-utilization snapshot: assigned vs available vs under-repair vs other. */
@Service
public class AssetUtilizationService {

    private final AssetUtilizationRepository repository;

    public AssetUtilizationService(AssetUtilizationRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public AssetUtilizationResponse build() {
        Map<String, Long> byStatus = new HashMap<>();
        for (Object[] row : repository.countByStatus()) {
            byStatus.put((String) row[0], ((Number) row[1]).longValue());
        }

        long assigned    = byStatus.getOrDefault("ASSIGNED", 0L);
        long available   = byStatus.getOrDefault("AVAILABLE", 0L);
        long underRepair = byStatus.getOrDefault("UNDER_REPAIR", 0L);
        long total       = byStatus.values().stream().mapToLong(Long::longValue).sum();
        long other       = total - assigned - available - underRepair;

        double utilizationRate = total == 0 ? 0.0 : round((double) assigned / total);
        return new AssetUtilizationResponse(total, assigned, available, underRepair, other, utilizationRate);
    }

    private static double round(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
