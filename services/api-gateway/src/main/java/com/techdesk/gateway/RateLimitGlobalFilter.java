package com.techdesk.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Distributed fixed-window rate limiter (Phase 6.4, roadmap 6.4). Two independent policies:
 * <ul>
 *     <li>Global: 100 req/min keyed by authenticated userId (or client IP when unauthenticated).</li>
 *     <li>Auth endpoints (/api/auth/**): an ADDITIONAL 10 req/min keyed by client IP — the
 *         brute-force surface (login / refresh).</li>
 * </ul>
 * Backed by a single atomic Redis INCR+PEXPIRE Lua script. Fails OPEN on any Redis error so an
 * infrastructure blip never takes the platform offline. Runs after {@link JwtRoleAuthorizationFilter}
 * (HIGHEST+1) so the verified userId (an exchange attribute) is available.
 */
@Component
public class RateLimitGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RateLimitGlobalFilter.class);

    /** Set by {@link JwtRoleAuthorizationFilter} once the token signature is verified. */
    static final String USER_ID_ATTR = "techdesk.userId";

    private final ReactiveStringRedisTemplate redis;
    private final RedisScript<Long> script;
    private final GatewaySecurityProperties props;

    public RateLimitGlobalFilter(ReactiveStringRedisTemplate redis,
                                 RedisScript<Long> rateLimitScript,
                                 GatewaySecurityProperties props) {
        this.redis = redis;
        this.script = rateLimitScript;
        this.props = props;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();

        // CORS preflight carries no credentials/body — never rate limited.
        if ("OPTIONS".equalsIgnoreCase(request.getMethod() != null ? request.getMethod().name() : "")) {
            return chain.filter(exchange);
        }

        String clientIp = clientIp(request);
        String userId = (String) exchange.getAttributes().get(USER_ID_ATTR);

        // Global per-user policy (falls back to per-IP for unauthenticated traffic).
        GatewaySecurityProperties.Window userWin = props.getRateLimit().getUser();
        String globalKey = (userId != null && !userId.isBlank())
                ? "rl:user:" + userId
                : "rl:ip:" + clientIp;

        Mono<Boolean> globalCheck = withinLimit(globalKey, userWin);

        // Auth endpoints get an ADDITIONAL tighter per-IP policy (the brute-force surface).
        // The global policy is always evaluated first; Retry-After reflects whichever window tripped.
        if (path.startsWith("/api/auth/")) {
            GatewaySecurityProperties.Window authWin = props.getRateLimit().getAuthIp();
            return globalCheck.flatMap(gOk -> {
                if (!gOk) {
                    return reject(exchange, userWin.getWindowSeconds());
                }
                return withinLimit("rl:auth-ip:" + clientIp, authWin).flatMap(aOk ->
                        aOk ? chain.filter(exchange) : reject(exchange, authWin.getWindowSeconds()));
            });
        }

        return globalCheck.flatMap(ok ->
                ok ? chain.filter(exchange) : reject(exchange, userWin.getWindowSeconds()));
    }

    /** True if the request is within the window's limit. Fails OPEN (true) on Redis error. */
    private Mono<Boolean> withinLimit(String key, GatewaySecurityProperties.Window win) {
        long windowMs = win.getWindowSeconds() * 1000L;
        return redis.execute(script, List.of(key), List.of(String.valueOf(windowMs)))
                .single(0L)
                .map(count -> count <= win.getLimit())
                .onErrorResume(ex -> {
                    log.warn("Rate-limit Redis check failed for key {} — failing open: {}", key, ex.getMessage());
                    return Mono.just(true);
                });
    }

    private Mono<Void> reject(ServerWebExchange exchange, int retryAfterSeconds) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().add(HttpHeaders.CONTENT_TYPE, "application/json");
        response.getHeaders().add(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        byte[] body = ("{\"error\":\"rate_limit_exceeded\",\"message\":\"Too many requests. Retry later.\","
                + "\"retryAfterSeconds\":" + retryAfterSeconds + "}").getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }

    /** First X-Forwarded-For hop when present (gateway is the trusted ingress), else remote address. */
    private String clientIp(ServerHttpRequest request) {
        String xff = request.getHeaders().getFirst("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        InetSocketAddress remote = request.getRemoteAddress();
        return (remote != null && remote.getAddress() != null)
                ? remote.getAddress().getHostAddress()
                : "unknown";
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 2;
    }
}
