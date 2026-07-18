package com.techdesk.audit.common;

/** Thrown when a supplied audit query date range is invalid (from after to). */
public class InvalidDateRangeException extends RuntimeException {
    public InvalidDateRangeException(String message) {
        super(message);
    }
}
