package com.techdesk.report.ticketsummary;

import com.techdesk.report.common.DateRange;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/** Builds the ticket-summary report: totals, open/resolved counts, average resolution time. */
@Service
public class TicketSummaryService {

    // Terminal states — a ticket in one of these is no longer "open".
    private static final Set<String> RESOLVED_STATES = Set.of("RESOLVED", "CLOSED");
    private static final Set<String> NON_OPEN_STATES = Set.of("RESOLVED", "CLOSED", "CANCELLED");

    private final TicketSummaryRepository repository;

    public TicketSummaryService(TicketSummaryRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public TicketSummaryResponse build(DateRange range) {
        List<Object[]> rows = repository.countByStatus(range.from(), range.to());

        long total = 0, open = 0, resolved = 0;
        for (Object[] row : rows) {
            String status = (String) row[0];
            long count = ((Number) row[1]).longValue();
            total += count;
            if (RESOLVED_STATES.contains(status)) resolved += count;
            if (!NON_OPEN_STATES.contains(status)) open += count;
        }

        Double avgSeconds = repository.avgResolutionSeconds(range.from(), range.to());
        double avgHours = avgSeconds == null ? 0.0 : round(avgSeconds / 3600.0);

        return new TicketSummaryResponse(total, open, resolved, avgHours, range.from(), range.to());
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
