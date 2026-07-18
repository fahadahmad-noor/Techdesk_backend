package com.techdesk.report.common;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Inclusive reporting date range as timestamps. {@code from}/{@code to} default to the last
 * 30 days when not supplied; {@code from} must not be after {@code to}.
 */
public record DateRange(LocalDateTime from, LocalDateTime to) {

    private static final int DEFAULT_WINDOW_DAYS = 30;

    /** Builds a range from optional ISO dates, applying defaults and validation. */
    public static DateRange of(LocalDate from, LocalDate to) {
        LocalDate toDate = (to != null) ? to : LocalDate.now();
        LocalDate fromDate = (from != null) ? from : toDate.minusDays(DEFAULT_WINDOW_DAYS);

        if (fromDate.isAfter(toDate)) {
            throw new InvalidDateRangeException(
                    "'from' (" + fromDate + ") must not be after 'to' (" + toDate + ")");
        }
        // Inclusive: from 00:00:00 of fromDate to 23:59:59.999999999 of toDate.
        return new DateRange(fromDate.atStartOfDay(), toDate.atTime(LocalTime.MAX));
    }
}
