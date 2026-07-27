package com.techdesk.report.categorybreakdown;

import com.techdesk.report.common.DateRange;
import com.techdesk.report.common.entity.ReportCategory;
import com.techdesk.report.common.repository.CategoryLookupRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryBreakdownServiceTest {

    @Mock CategoryBreakdownRepository repository;
    @Mock CategoryLookupRepository categoryLookup;

    private final DateRange range = DateRange.of(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31));

    private ReportCategory category(UUID id, String name) {
        ReportCategory c = mock(ReportCategory.class);
        lenient().when(c.getId()).thenReturn(id);
        lenient().when(c.getName()).thenReturn(name);
        return c;
    }

    @Test
    @DisplayName("build — sorts by volume desc, resolves names, limits top3")
    void buildsBreakdownWithTop3() {
        UUID c1 = UUID.randomUUID(), c2 = UUID.randomUUID(), c3 = UUID.randomUUID(), c4 = UUID.randomUUID();
        // Build entity mocks BEFORE any when() chain — nesting stubbing inside thenReturn(...) breaks Mockito.
        var cats = List.of(category(c1, "VPN"), category(c2, "Laptop"),
                category(c3, "Network"), category(c4, "Printer"));
        when(repository.countByCategory(any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{c1, 10L},
                new Object[]{c2, 40L},
                new Object[]{c3, 25L},
                new Object[]{c4, 5L}
        ));
        when(categoryLookup.findAllById(any())).thenReturn(cats);

        CategoryBreakdownResponse r = new CategoryBreakdownService(repository, categoryLookup).build(range);

        assertThat(r.categories()).hasSize(4);
        assertThat(r.categories().get(0).categoryName()).isEqualTo("Laptop"); // 40, highest
        assertThat(r.top3()).hasSize(3);
        assertThat(r.top3()).extracting(CategoryBreakdownResponse.CategoryCount::categoryName)
                .containsExactly("Laptop", "Network", "VPN"); // 40, 25, 10
    }
}
