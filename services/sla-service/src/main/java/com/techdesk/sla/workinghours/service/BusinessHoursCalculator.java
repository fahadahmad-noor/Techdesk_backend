package com.techdesk.sla.workinghours.service;

import com.techdesk.sla.workinghours.entity.TenantWorkingHours;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Business-hours-aware SLA time arithmetic (Phase 6.1 challenge task + Phase 6.2 holidays).
 *
 * <p>SLA time only accrues during a tenant's configured working windows. Weekends, non-working
 * days, and configured public holidays are skipped, and time outside the daily window (before
 * start / after end) does not count. When no weekly schedule is configured (empty list or every
 * day non-working) the calculator falls back to plain 24/7 calendar time — and in that 24/7 mode
 * holidays are intentionally ignored, since there is no working-hours concept to pause.
 *
 * <p>Each public method has a schedule-only overload (kept for backward compatibility) that
 * delegates with an empty holiday set, and a holiday-aware overload.
 *
 * <p>The day-advance step always jumps to the start of the next calendar day and lets the main
 * loop normalise the cursor up to that day's configured start time — correct even when different
 * days have different start times.
 */
@Service
public class BusinessHoursCalculator {

    // Safety cap so a pathological schedule (e.g. every day a holiday) can never spin forever.
    private static final int MAX_DAY_HOPS = 4000;

    // ---- schedule-only overloads (delegate with no holidays) ----

    public LocalDateTime calculateSlaDeadline(LocalDateTime startAt, int resolutionHours,
                                              List<TenantWorkingHours> schedule) {
        return calculateSlaDeadline(startAt, resolutionHours, schedule, Set.of());
    }

    public long getRemainingBusinessMinutes(LocalDateTime now, LocalDateTime slaDueAt,
                                            List<TenantWorkingHours> schedule) {
        return getRemainingBusinessMinutes(now, slaDueAt, schedule, Set.of());
    }

    public boolean isWithinBusinessHours(LocalDateTime moment, List<TenantWorkingHours> schedule) {
        return isWithinBusinessHours(moment, schedule, Set.of());
    }

    // ---- holiday-aware overloads ----

    /**
     * Returns the timestamp by which a ticket must be resolved, counting only working minutes
     * from {@code startAt} forward and skipping weekends, non-working days, and holidays.
     */
    public LocalDateTime calculateSlaDeadline(LocalDateTime startAt, int resolutionHours,
                                              List<TenantWorkingHours> schedule, Set<LocalDate> holidays) {
        Map<String, TenantWorkingHours> byDay = index(schedule);
        if (!hasAnyWorkingDay(byDay)) {
            return startAt.plusHours(resolutionHours); // 24/7 fallback (holidays ignored)
        }
        Set<LocalDate> hol = holidays == null ? Set.of() : holidays;

        long minutesRemaining = (long) resolutionHours * 60;
        LocalDateTime cursor = startAt;

        for (int hops = 0; minutesRemaining > 0 && hops < MAX_DAY_HOPS; ) {
            TenantWorkingHours day = workingDayAt(cursor, byDay, hol);
            if (day == null) {
                cursor = nextDayStart(cursor);
                hops++;
                continue;
            }

            LocalTime t = cursor.toLocalTime();
            if (t.isBefore(day.getStartTime())) {
                cursor = cursor.toLocalDate().atTime(day.getStartTime());
                continue;
            }
            if (!t.isBefore(day.getEndTime())) {
                cursor = nextDayStart(cursor);
                hops++;
                continue;
            }

            LocalDateTime closeToday = cursor.toLocalDate().atTime(day.getEndTime());
            long minutesAvailableToday = Duration.between(cursor, closeToday).toMinutes();

            if (minutesAvailableToday >= minutesRemaining) {
                return cursor.plusMinutes(minutesRemaining);
            }
            minutesRemaining -= minutesAvailableToday;
            cursor = nextDayStart(closeToday);
            hops++;
        }
        return cursor;
    }

    /**
     * Working minutes between {@code now} and {@code slaDueAt}. Positive when the deadline is in
     * the future, negative when it has already passed. Skips weekends/non-working days/holidays.
     */
    public long getRemainingBusinessMinutes(LocalDateTime now, LocalDateTime slaDueAt,
                                            List<TenantWorkingHours> schedule, Set<LocalDate> holidays) {
        Map<String, TenantWorkingHours> byDay = index(schedule);
        if (!hasAnyWorkingDay(byDay)) {
            return Duration.between(now, slaDueAt).toMinutes(); // 24/7 fallback
        }
        Set<LocalDate> hol = holidays == null ? Set.of() : holidays;
        if (!slaDueAt.isAfter(now)) {
            return -businessMinutesBetween(slaDueAt, now, byDay, hol);
        }
        return businessMinutesBetween(now, slaDueAt, byDay, hol);
    }

    /** True when {@code moment} falls inside a working window (or no weekly schedule is configured). */
    public boolean isWithinBusinessHours(LocalDateTime moment, List<TenantWorkingHours> schedule,
                                         Set<LocalDate> holidays) {
        Map<String, TenantWorkingHours> byDay = index(schedule);
        if (!hasAnyWorkingDay(byDay)) {
            return true;
        }
        Set<LocalDate> hol = holidays == null ? Set.of() : holidays;
        TenantWorkingHours day = workingDayAt(moment, byDay, hol);
        if (day == null) {
            return false;
        }
        LocalTime t = moment.toLocalTime();
        return !t.isBefore(day.getStartTime()) && t.isBefore(day.getEndTime());
    }

    // Counts working minutes in [from, to) assuming from <= to.
    private long businessMinutesBetween(LocalDateTime from, LocalDateTime to,
                                        Map<String, TenantWorkingHours> byDay, Set<LocalDate> holidays) {
        long total = 0;
        LocalDateTime cursor = from;

        for (int hops = 0; cursor.isBefore(to) && hops < MAX_DAY_HOPS; ) {
            TenantWorkingHours day = workingDayAt(cursor, byDay, holidays);
            if (day == null) {
                cursor = nextDayStart(cursor);
                hops++;
                continue;
            }

            LocalTime t = cursor.toLocalTime();
            if (t.isBefore(day.getStartTime())) {
                cursor = cursor.toLocalDate().atTime(day.getStartTime());
                continue;
            }
            if (!t.isBefore(day.getEndTime())) {
                cursor = nextDayStart(cursor);
                hops++;
                continue;
            }

            LocalDateTime closeToday = cursor.toLocalDate().atTime(day.getEndTime());
            LocalDateTime windowEnd = closeToday.isBefore(to) ? closeToday : to;
            total += Duration.between(cursor, windowEnd).toMinutes();

            if (windowEnd.equals(to)) {
                break;
            }
            cursor = nextDayStart(closeToday);
            hops++;
        }
        return total;
    }

    // Returns the working-hours row for the cursor's date, or null if that date is a weekend,
    // a non-working day, or a configured holiday.
    private static TenantWorkingHours workingDayAt(LocalDateTime cursor,
                                                   Map<String, TenantWorkingHours> byDay,
                                                   Set<LocalDate> holidays) {
        if (holidays.contains(cursor.toLocalDate())) {
            return null;
        }
        TenantWorkingHours day = byDay.get(dayKey(cursor));
        return (day == null || !day.isWorkingDay()) ? null : day;
    }

    private static LocalDateTime nextDayStart(LocalDateTime dt) {
        return dt.toLocalDate().plusDays(1).atStartOfDay();
    }

    private static Map<String, TenantWorkingHours> index(List<TenantWorkingHours> schedule) {
        Map<String, TenantWorkingHours> byDay = new HashMap<>();
        if (schedule != null) {
            for (TenantWorkingHours w : schedule) {
                byDay.put(w.getDayOfWeek(), w);
            }
        }
        return byDay;
    }

    private static boolean hasAnyWorkingDay(Map<String, TenantWorkingHours> byDay) {
        return byDay.values().stream().anyMatch(TenantWorkingHours::isWorkingDay);
    }

    // DayOfWeek.MONDAY → "MON", etc. (first three letters uppercase match the CHECK constraint).
    private static String dayKey(LocalDateTime dt) {
        return dt.getDayOfWeek().name().substring(0, 3);
    }
}
