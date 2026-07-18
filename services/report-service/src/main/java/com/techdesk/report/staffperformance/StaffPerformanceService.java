package com.techdesk.report.staffperformance;

import com.techdesk.report.common.DateRange;
import com.techdesk.report.common.entity.ReportUser;
import com.techdesk.report.common.repository.UserLookupRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Builds per-staff performance: resolved count, avg resolution time, SLA/response compliance. */
@Service
public class StaffPerformanceService {

    private final StaffPerformanceRepository repository;
    private final UserLookupRepository userLookup;

    public StaffPerformanceService(StaffPerformanceRepository repository,
                                   UserLookupRepository userLookup) {
        this.repository = repository;
        this.userLookup = userLookup;
    }

    @Transactional(readOnly = true)
    public List<StaffPerformanceRow> build(DateRange range) {
        List<StaffPerformanceProjection> rows = repository.aggregate(range.from(), range.to());

        List<UUID> staffIds = rows.stream().map(r -> UUID.fromString(r.getStaffId())).toList();
        Map<UUID, String> names = userLookup.findAllById(staffIds).stream()
                .collect(Collectors.toMap(ReportUser::getId, ReportUser::fullName));

        return rows.stream()
                .map(r -> {
                    UUID staffId = UUID.fromString(r.getStaffId());
                    double avgHours = r.getAvgResolutionSeconds() == null
                            ? 0.0 : round(r.getAvgResolutionSeconds() / 3600.0);
                    double slaCompliance = ratio(r.getCompliantResolvedCount(), r.getResolvedCount());
                    double responseCompliance = ratio(r.getResponseCompliantCount(), r.getResponseEligibleCount());
                    return new StaffPerformanceRow(
                            staffId,
                            names.getOrDefault(staffId, "(unknown)"),
                            r.getResolvedCount(),
                            avgHours,
                            slaCompliance,
                            responseCompliance);
                })
                .sorted(Comparator.comparingLong(StaffPerformanceRow::resolvedCount).reversed())
                .toList();
    }

    // Compliance ratio in [0,1]; 0 when there is nothing to measure (avoids divide-by-zero).
    private static double ratio(long numerator, long denominator) {
        return denominator == 0 ? 0.0 : round((double) numerator / denominator);
    }

    private static double round(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
