package com.techdesk.gateway;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Gateway-level RBAC layer (roadmap Week 2, section 4.1 challenge — "triple-layer RBAC":
 * this is layer 1; @RequiresPermission AOP and Postgres RLS are layers 2 and 3, downstream).
 * <p>
 * Unlike the JWT-payload reading that was deliberately removed from tenant resolution (reading
 * an UNVERIFIED payload is unsafe), this filter verifies the JWT signature with the same shared
 * secret every downstream service uses before trusting any claim from it. Two responsibilities:
 * <ol>
 *     <li>Reject requests to protected paths that are missing a validly-signed token entirely
 *     (the roadmap's "reject requests missing required role claim in JWT").</li>
 *     <li>Fall back to resolving X-Tenant-ID from the verified JWT's tenantId claim when the
 *     subdomain-based {@link TenantHeaderFilter} didn't find one — completing the "subdomain OR
 *     JWT, whichever arrives first" requirement from Week 1.</li>
 * </ol>
 * Fine-grained per-endpoint permission checks are intentionally NOT duplicated here — that
 * remains the AOP layer's job. This filter only does route-level role gating for the small set
 * of routes that need a specific role (e.g. Super-Admin-only tenant management) plus a basic
 * "is there even a valid token" gate for everything else.
 */
@Component
public class JwtRoleAuthorizationFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtRoleAuthorizationFilter.class);

    private final SecretKey signingKey;

    public JwtRoleAuthorizationFilter(@Value("${jwt.secret}") String secret) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();

        // CORS preflight carries no Authorization header — let CorsWebFilter answer it.
        if (request.getMethod() != null && "OPTIONS".equalsIgnoreCase(request.getMethod().name())) {
            return chain.filter(exchange);
        }

        // Public paths — no token required at the gateway (downstream still enforces its own rules).
        // accept-invite is deliberately unauthenticated: the invited user has no credentials yet.
        if (path.startsWith("/api/auth/") || path.startsWith("/actuator/")
                || path.equals("/api/users/accept-invite")) {
            return chain.filter(exchange);
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "Missing bearer token");
        }

        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(authHeader.substring(7))
                    .getPayload();
        } catch (JwtException | IllegalArgumentException ex) {
            log.warn("Gateway rejected request to {}: invalid JWT ({})", path, ex.getMessage());
            return reject(exchange, HttpStatus.UNAUTHORIZED, "Invalid or expired token");
        }

        String role = claims.get("role", String.class);
        if (role == null || role.isBlank()) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "Token is missing required role claim");
        }

        // Expose the verified subject so the downstream RateLimitGlobalFilter can key
        // its per-user policy without re-parsing the token.
        if (claims.getSubject() != null) {
            exchange.getAttributes().put(RateLimitGlobalFilter.USER_ID_ATTR, claims.getSubject());
        }

        if (path.startsWith("/api/tenants") && !"SUPER_ADMIN".equals(role)) {
            log.warn("Gateway rejected request to {}: role {} is not SUPER_ADMIN", path, role);
            return reject(exchange, HttpStatus.FORBIDDEN, "SUPER_ADMIN role required");
        }

        // Fill in X-Tenant-ID from the verified token only if the subdomain resolver
        // (TenantHeaderFilter, which runs first) didn't already set one.
        if (request.getHeaders().getFirst("X-Tenant-ID") == null) {
            String tenantId = claims.get("tenantId", String.class);
            if (tenantId != null && !tenantId.isBlank()) {
                ServerHttpRequest mutated = request.mutate().header("X-Tenant-ID", tenantId).build();
                return chain.filter(exchange.mutate().request(mutated).build());
            }
        }

        return chain.filter(exchange);
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().add(HttpHeaders.CONTENT_TYPE, "application/json");
        byte[] body = ("{\"status\":" + status.value() + ",\"error\":\"" + status.getReasonPhrase()
                + "\",\"message\":\"" + message + "\"}").getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
