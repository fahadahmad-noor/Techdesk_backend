package com.techdesk.report.slabreaches;

import com.techdesk.report.common.DateRange;
import com.techdesk.report.common.entity.ReportCategory;
import com.techdesk.report.common.entity.ReportUser;
import com.techdesk.report.common.repository.CategoryLookupRepository;
import com.techdesk.report.common.repository.UserLookupRepository;
import com.techdesk.report.slabreaches.SlaBreachResponse.NamedCount;
import com.techdesk.report.slabreaches.SlaBreachResponse.PeriodCount;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Builds the SLA breaches report: counts by category, by staff, and by day. */
@Service
public class SlaBreachService {

    private final SlaBreachRepository repository;
    private final CategoryLookupRepository categoryLookup;
    private final UserLookupRepository userLookup;

    public SlaBreachService(SlaBreachRepository repository,
                            CategoryLookupRepository categoryLookup,
                            UserLookupRepository userLookup) {
        this.repository = repository;
        this.categoryLookup = categoryLookup;
        this.userLookup = userLookup;
    }

    @Transactional(readOnly = true)
    public SlaBreachResponse build(DateRange range) {
        List<Object[]> catRows = repository.breachesByCategory(range.from(), range.to());
        List<Object[]> staffRows = repository.breachesByStaff(range.from(), range.to());
        List<Object[]> dayRows = repository.breachesByDay(range.from(), range.to());

        Map<UUID, String> catNames = categoryLookup
                .findAllById(catRows.stream().map(r -> (UUID) r[0]).toList()).stream()
                .collect(Collectors.toMap(ReportCategory::getId, ReportCategory::getName));
        Map<UUID, String> staffNames = userLookup
                .findAllById(staffRows.stream().map(r -> (UUID) r[0]).toList()).stream()
                .collect(Collectors.toMap(ReportUser::getId, ReportUser::fullName));

        List<NamedCount> byCategory = catRows.stream()
                .map(r -> new NamedCount(catNames.getOrDefault((UUID) r[0], "(unknown)"),
                        ((Number) r[1]).longValue()))
                .sorted(Comparator.comparingLong(NamedCount::breachCount).reversed())
                .toList();

        List<NamedCount> byStaff = staffRows.stream()
                .map(r -> new NamedCount(staffNames.getOrDefault((UUID) r[0], "(unknown)"),
                        ((Number) r[1]).longValue()))
                .sorted(Comparator.comparingLong(NamedCount::breachCount).reversed())
                .toList();

        List<PeriodCount> byPeriod = dayRows.stream()
                .map(r -> new PeriodCount((String) r[0], ((Number) r[1]).longValue()))
                .toList();

        long total = byCategory.stream().mapToLong(NamedCount::breachCount).sum();
        return new SlaBreachResponse(total, byCategory, byStaff, byPeriod);
    }
}
