package com.techdesk.report.ticketsummary;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/** Ticket summary over a date range. */
public record TicketSummaryResponse(
        long total,
        long open,
        long resolved,
        double avgResolutionHours,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime from,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime to
) {}
