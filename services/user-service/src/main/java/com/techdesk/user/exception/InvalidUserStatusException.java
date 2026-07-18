package com.techdesk.user.exception;

/**
 * Thrown when a user update supplies a status value outside the permitted set
 * (Phase 6.4 review — prevents arbitrary status injection via mass assignment).
 */
public class InvalidUserStatusException extends RuntimeException {
    public InvalidUserStatusException(String status) {
        super("Invalid user status: '" + status + "'");
    }
}
