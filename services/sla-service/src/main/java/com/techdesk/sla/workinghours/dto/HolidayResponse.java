package com.techdesk.sla.workinghours.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.techdesk.sla.workinghours.entity.TenantHoliday;

import java.time.LocalDate;
import java.util.UUID;

/** Response view of a tenant holiday. */
public record HolidayResponse(
        UUID id,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate holidayDate,
        String label
) {
    public static HolidayResponse from(TenantHoliday h) {
        return new HolidayResponse(h.getId(), h.getHolidayDate(), h.getLabel());
    }
}
