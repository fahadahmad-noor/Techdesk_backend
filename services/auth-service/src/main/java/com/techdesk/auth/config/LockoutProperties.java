package com.techdesk.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Account-lockout policy (Phase 6.4, roadmap 6.4): N failed attempts within a rolling
 * window lock the account for a fixed duration. Env-overridable; defaults meet the spec
 * (5 attempts / 10 min window / 15 min lock).
 */
@ConfigurationProperties(prefix = "security.lockout")
public class LockoutProperties {

    private int maxAttempts = 5;
    private long windowSeconds = 600;
    private long lockSeconds = 900;

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    public long getWindowSeconds() {
        return windowSeconds;
    }

    public void setWindowSeconds(long windowSeconds) {
        this.windowSeconds = windowSeconds;
    }

    public long getLockSeconds() {
        return lockSeconds;
    }

    public void setLockSeconds(long lockSeconds) {
        this.lockSeconds = lockSeconds;
    }
}
