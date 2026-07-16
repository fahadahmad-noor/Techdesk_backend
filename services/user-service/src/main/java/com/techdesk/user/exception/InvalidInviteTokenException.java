package com.techdesk.user.exception;

public class InvalidInviteTokenException extends RuntimeException {
    public InvalidInviteTokenException(String message) {
        super(message);
    }
}
