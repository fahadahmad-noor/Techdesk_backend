package com.techdesk.sla.workinghours.exception;

import java.util.UUID;

public class HolidayNotFoundException extends RuntimeException {
    public HolidayNotFoundException(UUID id) {
        super("Holiday not found: " + id);
    }
}
