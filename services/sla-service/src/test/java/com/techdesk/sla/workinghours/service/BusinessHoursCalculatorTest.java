package com.techdesk.sla.workinghours.service;

import com.techdesk.sla.workinghours.entity.TenantWorkingHours;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the business-hours-aware SLA timer (Phase 6.1 challenge task).
 * Covers standard days, end-of-day crossover, weekend skips, after-hours creation,
 * the 24/7 fallback, exact-fit boundaries, and the warning-threshold calculation.
 *
 * <p>Anchor dates: 2024-01-01 is a Monday, so 01-05 = Friday, 01-06/07 = weekend,
 * 01-08 = the following Monday.
 */
class BusinessHoursCalculatorTest {

    private final BusinessHoursCalculator calculator = new BusinessHoursCalculator();

    // Standard Mon-Fri 09:00-18:00, weekend off.
    private static List<TenantWorkingHours> monToFri9to18() {
        List<TenantWorkingHours> s = new ArrayList<>();
        for (String d : List.of("MON", "TUE", "WED", "THU", "FRI")) {
            s.add(new TenantWorkingHours(UUID.randomUUID(), d,
                    LocalTime.of(9, 0), LocalTime.of(18, 0), true));
        }
        for (String d : List.of("SAT", "SUN")) {
            s.add(new TenantWorkingHours(UUID.randomUUID(), d,
                    LocalTime.of(9, 0), LocalTime.of(18, 0), false));
        }
        return s;
    }

    @Test
    @DisplayName("EC1 STANDARD — Mon 10:00 + 4h = Mon 14:00")
    void standardWorkingDay() {
        LocalDateTime start = LocalDateTime.of(2024, 1, 1, 10, 0);
        LocalDateTime due = calculator.calculateSlaDeadline(start, 4, monToFri9to18());
        assertThat(due).isEqualTo(LocalDateTime.of(2024, 1, 1, 14, 0));
    }

    @Test
    @DisplayName("EC2 CROSSES_END_OF_DAY — Mon 16:00 + 4h = Tue 11:00")
    void crossesEndOfDay() {
        LocalDateTime start = LocalDateTime.of(2024, 1, 1, 16, 0);
        LocalDateTime due = calculator.calculateSlaDeadline(start, 4, monToFri9to18());
        assertThat(due).isEqualTo(LocalDateTime.of(2024, 1, 2, 11, 0));
    }

    @Test
    @DisplayName("EC3 WEEKEND_SKIP — Fri 16:00 + 4h = Mon 11:00")
    void weekendSkip() {
        LocalDateTime start = LocalDateTime.of(2024, 1, 5, 16, 0); // Friday
        LocalDateTime due = calculator.calculateSlaDeadline(start, 4, monToFri9to18());
        assertThat(due).isEqualTo(LocalDateTime.of(2024, 1, 8, 11, 0)); // following Monday
    }

    @Test
    @DisplayName("EC4 AFTER_HOURS_CREATION — Mon 20:00 + 2h = Tue 11:00")
    void afterHoursCreation() {
        LocalDateTime start = LocalDateTime.of(2024, 1, 1, 20, 0);
        LocalDateTime due = calculator.calculateSlaDeadline(start, 2, monToFri9to18());
        assertThat(due).isEqualTo(LocalDateTime.of(2024, 1, 2, 11, 0));
    }

    @Test
    @DisplayName("EC5 NO_SCHEDULE — empty schedule falls back to 24/7 calendar time")
    void noScheduleConfigured() {
        LocalDateTime start = LocalDateTime.of(2024, 1, 5, 16, 0); // Friday
        LocalDateTime due = calculator.calculateSlaDeadline(start, 4, List.of());
        assertThat(due).isEqualTo(LocalDateTime.of(2024, 1, 5, 20, 0)); // pure +4h
    }

    @Test
    @DisplayName("EC6 EXACT_FIT — Mon 08:00 (before open) + 9h = Mon 18:00")
    void exactFitFullDay() {
        LocalDateTime start = LocalDateTime.of(2024, 1, 1, 8, 0); // before opening
        LocalDateTime due = calculator.calculateSlaDeadline(start, 9, monToFri9to18());
        // Clock starts at 09:00; 9 working hours lands exactly on close at 18:00.
        assertThat(due).isEqualTo(LocalDateTime.of(2024, 1, 1, 18, 0));
    }

    @Test
    @DisplayName("EC7 WARNING_THRESHOLD — 58 working minutes remain triggers the warning window")
    void warningThresholdCheck() {
        LocalDateTime slaDueAt = LocalDateTime.of(2024, 1, 1, 10, 0);
        LocalDateTime now = slaDueAt.minusMinutes(58); // Mon 09:02, inside working hours
        long remaining = calculator.getRemainingBusinessMinutes(now, slaDueAt, monToFri9to18());
        assertThat(remaining).isEqualTo(58);
        assertThat(remaining).isBetween(0L, 60L); // would fire the SLA warning
    }

    @Test
    @DisplayName("Extra — remaining minutes span weekend correctly (Fri 17:30 → Mon 09:30 = 60 min)")
    void remainingSpansWeekend() {
        LocalDateTime now = LocalDateTime.of(2024, 1, 5, 17, 30);      // Friday 17:30 (30 min left Fri)
        LocalDateTime slaDueAt = LocalDateTime.of(2024, 1, 8, 9, 30);  // Monday 09:30 (30 min into Mon)
        long remaining = calculator.getRemainingBusinessMinutes(now, slaDueAt, monToFri9to18());
        assertThat(remaining).isEqualTo(60);
    }

    @Test
    @DisplayName("Extra — deadline already passed returns negative working minutes")
    void deadlinePassedIsNegative() {
        LocalDateTime slaDueAt = LocalDateTime.of(2024, 1, 1, 10, 0);
        LocalDateTime now = LocalDateTime.of(2024, 1, 1, 11, 0); // 60 working minutes past
        long remaining = calculator.getRemainingBusinessMinutes(now, slaDueAt, monToFri9to18());
        assertThat(remaining).isEqualTo(-60);
    }

    @Test
    @DisplayName("Extra — isWithinBusinessHours true inside window, false on weekend")
    void withinBusinessHours() {
        assertThat(calculator.isWithinBusinessHours(
                LocalDateTime.of(2024, 1, 1, 12, 0), monToFri9to18())).isTrue();
        assertThat(calculator.isWithinBusinessHours(
                LocalDateTime.of(2024, 1, 6, 12, 0), monToFri9to18())).isFalse(); // Saturday
        assertThat(calculator.isWithinBusinessHours(
                LocalDateTime.of(2024, 1, 1, 8, 0), monToFri9to18())).isFalse();  // before open
    }

    // ---- Public holidays (Phase 6.2, deferred 6.1 stretch goal) ----

    @Test
    @DisplayName("HOLIDAY_MIDWEEK — Mon 16:00 + 4h with Tue a holiday = Wed 11:00")
    void holidaySkippedMidweek() {
        Set<LocalDate> holidays = Set.of(LocalDate.of(2024, 1, 2)); // Tuesday off
        LocalDateTime start = LocalDateTime.of(2024, 1, 1, 16, 0);
        LocalDateTime due = calculator.calculateSlaDeadline(start, 4, monToFri9to18(), holidays);
        // 2h Mon (16-18), skip Tue holiday, 2h Wed from 09:00 = Wed 11:00.
        assertThat(due).isEqualTo(LocalDateTime.of(2024, 1, 3, 11, 0));
    }

    @Test
    @DisplayName("HOLIDAY_AFTER_WEEKEND — Fri 16:00 + 4h with following Mon a holiday = Tue 11:00")
    void holidayAfterWeekend() {
        Set<LocalDate> holidays = Set.of(LocalDate.of(2024, 1, 8)); // Monday off
        LocalDateTime start = LocalDateTime.of(2024, 1, 5, 16, 0); // Friday
        LocalDateTime due = calculator.calculateSlaDeadline(start, 4, monToFri9to18(), holidays);
        // 2h Fri, skip Sat+Sun, skip Mon holiday, 2h Tue from 09:00 = Tue 11:00.
        assertThat(due).isEqualTo(LocalDateTime.of(2024, 1, 9, 11, 0));
    }

    @Test
    @DisplayName("HOLIDAY_REMAINING — remaining minutes skip a holiday between now and due")
    void remainingSkipsHoliday() {
        Set<LocalDate> holidays = Set.of(LocalDate.of(2024, 1, 2)); // Tuesday off
        LocalDateTime now = LocalDateTime.of(2024, 1, 1, 17, 0);      // Mon 17:00 (1h left Mon)
        LocalDateTime due = LocalDateTime.of(2024, 1, 3, 10, 0);      // Wed 10:00 (1h into Wed)
        long remaining = calculator.getRemainingBusinessMinutes(now, due, monToFri9to18(), holidays);
        // 60 min Mon + 0 (Tue holiday) + 60 min Wed = 120.
        assertThat(remaining).isEqualTo(120);
    }

    @Test
    @DisplayName("HOLIDAY_IGNORED_24_7 — with no weekly schedule, holidays don't apply")
    void holidayIgnoredWhen24x7() {
        Set<LocalDate> holidays = Set.of(LocalDate.of(2024, 1, 2));
        LocalDateTime start = LocalDateTime.of(2024, 1, 1, 16, 0);
        LocalDateTime due = calculator.calculateSlaDeadline(start, 24, List.of(), holidays);
        assertThat(due).isEqualTo(LocalDateTime.of(2024, 1, 2, 16, 0)); // pure +24h calendar
    }
}
