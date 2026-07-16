package com.techdesk.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

// Resolves X-Tenant-ID from subdomain — the primary resolution path.
// JWT-based fallback (only when no subdomain is present) is handled separately by
// JwtRoleAuthorizationFilter, which verifies the JWT's signature first — reading a JWT
// payload without signature verification would be a security risk, so that path never
// happens here.
@Component
public class TenantHeaderFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(TenantHeaderFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        String host = request.getHeaders().getFirst(HttpHeaders.HOST);
        String tenantId = (host != null) ? extractTenantFromHost(host) : null;

        if (tenantId != null) {
            log.debug("Resolved tenant '{}' from subdomain for path: {}", tenantId, request.getPath());
            ServerHttpRequest mutated = request.mutate()
                    .header("X-Tenant-ID", tenantId)
                    .build();
            return chain.filter(exchange.mutate().request(mutated).build());
        }

        return chain.filter(exchange);
    }

    // Extracts subdomain: "company-a.techdesk.com" → "company-a"
    // Returns null for www, api, localhost, or single-part hosts
    private String extractTenantFromHost(String host) {
        String cleanHost = host.split(":")[0];
        String[] parts = cleanHost.split("\\.");

        if (parts.length >= 2) {
            String subdomain = parts[0];
            if (!subdomain.equalsIgnoreCase("www")
                    && !subdomain.equalsIgnoreCase("api")
                    && !subdomain.equalsIgnoreCase("localhost")
                    && !subdomain.equalsIgnoreCase("127")
                    && !subdomain.equalsIgnoreCase("techdesk")) {
                return subdomain;
            }
        }
        return null;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
