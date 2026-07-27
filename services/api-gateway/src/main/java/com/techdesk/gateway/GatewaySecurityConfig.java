package com.techdesk.gateway;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import org.springframework.web.cors.reactive.CorsWebFilter;

import java.util.List;

/**
 * Wires the Phase 6.4 security-hardening beans for the (reactive) API gateway:
 * a Redis-backed rate-limit script, and a credential-safe CORS filter restricted
 * to tenant domain patterns. Security response headers and the rate-limit check
 * itself live in dedicated {@code GlobalFilter}s.
 */
@Configuration
@EnableConfigurationProperties(GatewaySecurityProperties.class)
public class GatewaySecurityConfig {

    /**
     * Atomic fixed-window counter: increment the key; on the first hit of a new window
     * set its expiry to the window length (ms). Returns the current count so the caller
     * can compare against the limit and derive Retry-After from the remaining TTL.
     */
    @Bean
    public RedisScript<Long> rateLimitScript() {
        String lua =
                "local c = redis.call('INCR', KEYS[1]) " +
                "if c == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end " +
                "return c";
        return RedisScript.of(lua, Long.class);
    }

    @Bean
    public ReactiveStringRedisTemplate reactiveStringRedisTemplate(ReactiveRedisConnectionFactory factory) {
        return new ReactiveStringRedisTemplate(factory);
    }

    /**
     * CORS at the single ingress. Uses allowedOriginPatterns (wildcard-capable and
     * compatible with allowCredentials=true) so only origins matching a tenant domain
     * pattern are accepted. HIGHEST_PRECEDENCE so preflight is answered before auth.
     */
    @Bean
    public CorsWebFilter corsWebFilter(GatewaySecurityProperties props) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(props.getCors().getAllowedOriginPatterns());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Tenant-ID", "X-Requested-With"));
        config.setExposedHeaders(List.of("Retry-After"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsWebFilter((CorsConfigurationSource) source);
    }
}
