package com.techdesk.sla.workinghours.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Request to add a single tenant holiday. */
public record HolidayRequest(
        @NotNull @JsonFormat(pattern = "yyyy-MM-dd") LocalDate holidayDate,
        String label
) {}
