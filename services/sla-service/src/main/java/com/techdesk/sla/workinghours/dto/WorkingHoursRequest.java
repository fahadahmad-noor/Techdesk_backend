package com.techdesk.sla.workinghours.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalTime;

/** A single day's working window in a replace-full-schedule request. */
public record WorkingHoursRequest(
        @NotBlank
        @Pattern(regexp = "MON|TUE|WED|THU|FRI|SAT|SUN",
                 message = "dayOfWeek must be one of MON,TUE,WED,THU,FRI,SAT,SUN")
        String dayOfWeek,
        @NotNull @JsonFormat(pattern = "HH:mm[:ss]") LocalTime startTime,
        @NotNull @JsonFormat(pattern = "HH:mm[:ss]") LocalTime endTime,
        boolean isWorkingDay
) {}
