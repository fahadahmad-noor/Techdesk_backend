package com.techdesk.report.staffperformance;

import com.techdesk.report.common.DateRange;
import com.techdesk.report.common.entity.ReportUser;
import com.techdesk.report.common.repository.UserLookupRepository;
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
class StaffPerformanceServiceTest {

    @Mock StaffPerformanceRepository repository;
    @Mock UserLookupRepository userLookup;

    private final DateRange range = DateRange.of(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31));

    private StaffPerformanceProjection projection(UUID staffId, long resolved, Double avgSeconds,
                                                  long compliantResolved, long respCompliant, long respEligible) {
        StaffPerformanceProjection p = mock(StaffPerformanceProjection.class);
        lenient().when(p.getStaffId()).thenReturn(staffId.toString());
        lenient().when(p.getResolvedCount()).thenReturn(resolved);
        lenient().when(p.getAvgResolutionSeconds()).thenReturn(avgSeconds);
        lenient().when(p.getCompliantResolvedCount()).thenReturn(compliantResolved);
        lenient().when(p.getResponseCompliantCount()).thenReturn(respCompliant);
        lenient().when(p.getResponseEligibleCount()).thenReturn(respEligible);
        return p;
    }

    private ReportUser user(UUID id, String first, String last) {
        ReportUser u = mock(ReportUser.class);
        lenient().when(u.getId()).thenReturn(id);
        lenient().when(u.fullName()).thenReturn((first + " " + last).trim());
        return u;
    }

    @Test
    @DisplayName("build — computes compliance ratios, avg hours, and sorts by resolved desc")
    void buildsPerformance() {
        UUID s1 = UUID.randomUUID(), s2 = UUID.randomUUID();
        // s1: 10 resolved, avg 3600s=1h, 9 compliant -> 0.9; response 8/10 -> 0.8
        // s2: 4 resolved, avg 7200s=2h, 4 compliant -> 1.0; response 0 eligible -> 0.0
        // Build all mocks BEFORE the when() chains (nested stubbing inside thenReturn breaks Mockito).
        var projections = List.of(projection(s2, 4, 7200.0, 4, 0, 0), projection(s1, 10, 3600.0, 9, 8, 10));
        var users = List.of(user(s1, "Ali", "Khan"), user(s2, "Sara", "Ahmed"));
        when(repository.aggregate(any(), any())).thenReturn(projections);
        when(userLookup.findAllById(any())).thenReturn(users);

        List<StaffPerformanceRow> rows = new StaffPerformanceService(repository, userLookup).build(range);

        assertThat(rows).hasSize(2);
        // Sorted by resolvedCount desc -> s1 (10) first.
        StaffPerformanceRow first = rows.get(0);
        assertThat(first.staffName()).isEqualTo("Ali Khan");
        assertThat(first.resolvedCount()).isEqualTo(10);
        assertThat(first.avgResolutionHours()).isEqualTo(1.0);
        assertThat(first.slaComplianceRate()).isEqualTo(0.9);
        assertThat(first.responseComplianceRate()).isEqualTo(0.8);

        StaffPerformanceRow second = rows.get(1);
        assertThat(second.slaComplianceRate()).isEqualTo(1.0);
        assertThat(second.responseComplianceRate()).isZero(); // no eligible -> 0, no divide-by-zero
        assertThat(second.avgResolutionHours()).isEqualTo(2.0);
    }
}
