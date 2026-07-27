package com.techdesk.auth.service;

import com.techdesk.auth.config.LockoutProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginAttemptServiceTest {

    @Mock private RedisTemplate<String, String> redis;
    @Mock private ValueOperations<String, String> ops;

    private LoginAttemptService service;

    @BeforeEach
    void setUp() {
        LockoutProperties props = new LockoutProperties(); // defaults: 5 / 600 / 900
        lenient().when(redis.opsForValue()).thenReturn(ops);
        service = new LoginAttemptService(redis, props);
    }

    @Test
    void secondsUntilUnlock_reflectsLockKeyTtl() {
        when(redis.getExpire(contains("login_lock:"), eq(TimeUnit.SECONDS))).thenReturn(450L);
        assertThat(service.secondsUntilUnlock("tenant_a", "u@x.com")).isEqualTo(450L);
    }

    @Test
    void secondsUntilUnlock_zeroWhenNotLocked() {
        when(redis.getExpire(any(), eq(TimeUnit.SECONDS))).thenReturn(-2L);
        assertThat(service.secondsUntilUnlock("tenant_a", "u@x.com")).isZero();
    }

    @Test
    void firstFailure_setsWindowTtl_noLock() {
        when(ops.increment(contains("login_fail:"))).thenReturn(1L);
        boolean locked = service.recordFailure("tenant_a", "u@x.com");
        assertThat(locked).isFalse();
        verify(redis).expire(contains("login_fail:"), eq(Duration.ofSeconds(600)));
        verify(ops, never()).set(contains("login_lock:"), any(), any());
    }

    @Test
    void fifthFailure_setsLockAndClearsCounter() {
        when(ops.increment(contains("login_fail:"))).thenReturn(5L);
        boolean locked = service.recordFailure("tenant_a", "u@x.com");
        assertThat(locked).isTrue();
        verify(ops).set(contains("login_lock:"), eq("1"), eq(Duration.ofSeconds(900)));
        verify(redis).delete(contains("login_fail:"));
    }

    @Test
    void reset_deletesBothKeys() {
        service.reset("tenant_a", "u@x.com");
        verify(redis).delete(contains("login_fail:"));
        verify(redis).delete(contains("login_lock:"));
    }

    @Test
    void redisError_failsSafe_notLocked() {
        when(redis.getExpire(any(), any())).thenThrow(new RuntimeException("redis down"));
        assertThat(service.secondsUntilUnlock("tenant_a", "u@x.com")).isZero();
    }
}
