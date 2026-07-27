package com.techdesk.auth.exception;

/**
 * Thrown when a login is attempted against an account that is temporarily locked
 * due to repeated failed attempts (Phase 6.4 brute-force protection). Carries the
 * number of seconds until the lock expires so the caller can surface a Retry-After.
 */
public class AccountLockedException extends RuntimeException {

    private final long retryAfterSeconds;

    public AccountLockedException(long retryAfterSeconds) {
        super("Account temporarily locked due to too many failed login attempts");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
