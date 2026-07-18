package com.techdesk.report.ticketsummary;

import com.techdesk.report.common.DateRange;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketSummaryServiceTest {

    @Mock TicketSummaryRepository repository;

    private final DateRange range = DateRange.of(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31));

    @Test
    @DisplayName("build — sums totals, classifies open vs resolved, converts avg seconds to hours")
    void buildsSummary() {
        when(repository.countByStatus(any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{"OPEN", 5L},
                new Object[]{"IN_PROGRESS", 3L},
                new Object[]{"RESOLVED", 4L},
                new Object[]{"CLOSED", 2L},
                new Object[]{"CANCELLED", 1L}
        ));
        when(repository.avgResolutionSeconds(any(), any())).thenReturn(7200.0); // 2h

        TicketSummaryResponse r = new TicketSummaryService(repository).build(range);

        assertThat(r.total()).isEqualTo(15);          // 5+3+4+2+1
        assertThat(r.resolved()).isEqualTo(6);         // RESOLVED + CLOSED
        assertThat(r.open()).isEqualTo(8);             // OPEN + IN_PROGRESS (CANCELLED excluded)
        assertThat(r.avgResolutionHours()).isEqualTo(2.0);
    }

    @Test
    @DisplayName("build — null avg (no resolved tickets) yields 0 hours")
    void handlesNullAvg() {
        when(repository.countByStatus(any(), any())).thenReturn(List.<Object[]>of(new Object[]{"OPEN", 2L}));
        when(repository.avgResolutionSeconds(any(), any())).thenReturn(null);

        TicketSummaryResponse r = new TicketSummaryService(repository).build(range);

        assertThat(r.total()).isEqualTo(2);
        assertThat(r.resolved()).isZero();
        assertThat(r.avgResolutionHours()).isZero();
    }
}
