package com.techdesk.gateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RateLimitGlobalFilterTest {

    private ReactiveStringRedisTemplate redis;
    private GatewaySecurityProperties props;
    private GatewayFilterChain chain;
    private RateLimitGlobalFilter filter;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(ReactiveStringRedisTemplate.class);
        props = new GatewaySecurityProperties();
        chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());
        RedisScript<Long> script = mock(RedisScript.class);
        filter = new RateLimitGlobalFilter(redis, script, props);
    }

    @SuppressWarnings("unchecked")
    private void stubCount(long count) {
        when(redis.execute(any(RedisScript.class), anyList(), anyList()))
                .thenReturn(Flux.just(count));
    }

    private ServerWebExchange get(String path) {
        return MockServerWebExchange.from(
                MockServerHttpRequest.get(path).header("X-Forwarded-For", "1.2.3.4"));
    }

    @Test
    void underLimit_passesThrough() {
        stubCount(50L); // <= 100
        ServerWebExchange ex = get("/api/tickets");
        filter.filter(ex, chain).block();
        verify(chain).filter(ex);
        assertThat(ex.getResponse().getStatusCode()).isNull();
    }

    @Test
    void overGlobalLimit_returns429WithRetryAfter() {
        stubCount(101L); // > 100
        ServerWebExchange ex = get("/api/tickets");
        filter.filter(ex, chain).block();
        verify(chain, never()).filter(any());
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(ex.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("60");
    }

    @Test
    void authPath_overIpLimit_returns429() {
        // global ok (count 5 <= 100) but auth-ip window exceeded (11 > 10) on second script call.
        when(redis.execute(any(RedisScript.class), anyList(), anyList()))
                .thenReturn(Flux.just(5L))   // global
                .thenReturn(Flux.just(11L));  // auth-ip
        ServerWebExchange ex = get("/api/auth/login");
        filter.filter(ex, chain).block();
        verify(chain, never()).filter(any());
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void redisError_failsOpen() {
        when(redis.execute(any(RedisScript.class), anyList(), anyList()))
                .thenReturn(Flux.error(new RuntimeException("redis down")));
        ServerWebExchange ex = get("/api/tickets");
        filter.filter(ex, chain).block();
        verify(chain).filter(ex);
        assertThat(ex.getResponse().getStatusCode()).isNull();
    }

    @Test
    void optionsPreflight_isNeverRateLimited() {
        ServerWebExchange ex = MockServerWebExchange.from(MockServerHttpRequest.options("/api/tickets"));
        filter.filter(ex, chain).block();
        verify(chain).filter(ex);
    }
}
