package com.techdesk.report.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DateRangeTest {

    @Test
    @DisplayName("of — explicit range spans start-of-day to end-of-day inclusive")
    void explicitRange() {
        DateRange r = DateRange.of(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31));
        assertThat(r.from()).isEqualTo(LocalDate.of(2024, 1, 1).atStartOfDay());
        assertThat(r.to()).isEqualTo(LocalDate.of(2024, 1, 31).atTime(LocalTime.MAX));
    }

    @Test
    @DisplayName("of — null inputs default to the last 30 days")
    void defaultsToLast30Days() {
        DateRange r = DateRange.of(null, null);
        assertThat(r.from()).isBefore(r.to());
        assertThat(java.time.Duration.between(r.from(), r.to()).toDays()).isEqualTo(30);
    }

    @Test
    @DisplayName("of — from after to is rejected")
    void rejectsInvertedRange() {
        assertThatThrownBy(() -> DateRange.of(LocalDate.of(2024, 2, 1), LocalDate.of(2024, 1, 1)))
                .isInstanceOf(InvalidDateRangeException.class);
    }
}
