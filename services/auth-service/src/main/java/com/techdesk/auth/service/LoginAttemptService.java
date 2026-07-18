package com.techdesk.auth.service;

import com.techdesk.auth.config.LockoutProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Redis-backed brute-force lockout (Phase 6.4). Keys are namespaced by tenant so a failed-login
 * count in one tenant never affects another. Time-windowed semantics map directly onto Redis TTLs,
 * so no schema migration is required.
 * <ul>
 *     <li>{@code login_fail:{tenant}:{email}} — INT counter, TTL = window; reset on success.</li>
 *     <li>{@code login_lock:{tenant}:{email}} — presence => locked; TTL = lock duration.</li>
 * </ul>
 * All operations fail SAFE (no lock, allow the attempt) on a Redis error so an infra blip cannot
 * lock the whole user base out.
 */
@Service
@EnableConfigurationProperties(LockoutProperties.class)
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

    private final RedisTemplate<String, String> redisTemplate;
    private final LockoutProperties props;

    public LoginAttemptService(RedisTemplate<String, String> redisTemplate, LockoutProperties props) {
        this.redisTemplate = redisTemplate;
        this.props = props;
    }

    /** @return seconds remaining on the lock if the account is currently locked, else 0. */
    public long secondsUntilUnlock(String tenant, String email) {
        try {
            Long ttl = redisTemplate.getExpire(lockKey(tenant, email), TimeUnit.SECONDS);
            return (ttl != null && ttl > 0) ? ttl : 0L;
        } catch (RuntimeException ex) {
            log.warn("Lockout check failed (allowing attempt): {}", ex.getMessage());
            return 0L;
        }
    }

    /**
     * Record a failed login. On reaching the threshold, sets the lock key and clears the counter.
     * @return true if this failure tripped a NEW lock.
     */
    public boolean recordFailure(String tenant, String email) {
        try {
            String failKey = failKey(tenant, email);
            Long count = redisTemplate.opsForValue().increment(failKey);
            if (count != null && count == 1L) {
                redisTemplate.expire(failKey, Duration.ofSeconds(props.getWindowSeconds()));
            }
            if (count != null && count >= props.getMaxAttempts()) {
                redisTemplate.opsForValue().set(lockKey(tenant, email), "1",
                        Duration.ofSeconds(props.getLockSeconds()));
                redisTemplate.delete(failKey);
                log.warn("Account locked after {} failed attempts: tenant={} email={}", count, tenant, email);
                return true;
            }
        } catch (RuntimeException ex) {
            log.warn("Failed to record login failure (ignoring): {}", ex.getMessage());
        }
        return false;
    }

    /** Clear the failure counter (and any lock) after a successful login. */
    public void reset(String tenant, String email) {
        try {
            redisTemplate.delete(failKey(tenant, email));
            redisTemplate.delete(lockKey(tenant, email));
        } catch (RuntimeException ex) {
            log.warn("Failed to reset login attempts (ignoring): {}", ex.getMessage());
        }
    }

    public long lockSeconds() {
        return props.getLockSeconds();
    }

    private String failKey(String tenant, String email) {
        return "login_fail:" + ns(tenant) + ":" + email;
    }

    private String lockKey(String tenant, String email) {
        return "login_lock:" + ns(tenant) + ":" + email;
    }

    private String ns(String tenant) {
        return (tenant == null || tenant.isBlank()) ? "super" : tenant;
    }
}
