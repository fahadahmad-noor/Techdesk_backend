package com.techdesk.sla.workinghours.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.techdesk.sla.workinghours.entity.TenantWorkingHours;

import java.time.LocalTime;
import java.util.UUID;

/** Response view of one day's working window. */
public record WorkingHoursResponse(
        UUID id,
        String dayOfWeek,
        @JsonFormat(pattern = "HH:mm:ss") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm:ss") LocalTime endTime,
        boolean isWorkingDay
) {
    public static WorkingHoursResponse from(TenantWorkingHours w) {
        return new WorkingHoursResponse(
                w.getId(), w.getDayOfWeek(), w.getStartTime(), w.getEndTime(), w.isWorkingDay());
    }
}
