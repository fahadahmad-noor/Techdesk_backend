package com.techdesk.report.categorybreakdown;

import com.techdesk.report.categorybreakdown.CategoryBreakdownResponse.CategoryCount;
import com.techdesk.report.common.DateRange;
import com.techdesk.report.common.entity.ReportCategory;
import com.techdesk.report.common.repository.CategoryLookupRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Builds ticket volume by category and highlights the top 3 recurring categories. */
@Service
public class CategoryBreakdownService {

    private final CategoryBreakdownRepository repository;
    private final CategoryLookupRepository categoryLookup;

    public CategoryBreakdownService(CategoryBreakdownRepository repository,
                                    CategoryLookupRepository categoryLookup) {
        this.repository = repository;
        this.categoryLookup = categoryLookup;
    }

    @Transactional(readOnly = true)
    public CategoryBreakdownResponse build(DateRange range) {
        List<Object[]> rows = repository.countByCategory(range.from(), range.to());

        // Resolve category names in one batch.
        List<UUID> ids = rows.stream().map(r -> (UUID) r[0]).toList();
        Map<UUID, String> names = categoryLookup.findAllById(ids).stream()
                .collect(Collectors.toMap(ReportCategory::getId, ReportCategory::getName));

        List<CategoryCount> categories = rows.stream()
                .map(r -> {
                    UUID id = (UUID) r[0];
                    long count = ((Number) r[1]).longValue();
                    return new CategoryCount(id, names.getOrDefault(id, "(unknown)"), count);
                })
                .sorted(Comparator.comparingLong(CategoryCount::count).reversed())
                .toList();

        List<CategoryCount> top3 = categories.stream().limit(3).toList();
        return new CategoryBreakdownResponse(categories, top3);
    }
}
