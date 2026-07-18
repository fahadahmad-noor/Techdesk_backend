package com.techdesk.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Adds OWASP-recommended security response headers to every response leaving the gateway
 * (Phase 6.4, roadmap 6.4). Registered on beforeCommit so the headers are present regardless
 * of whether the response body was produced by a downstream service or short-circuited here.
 */
@Component
public class SecurityHeadersGlobalFilter implements GlobalFilter, Ordered {

    private final GatewaySecurityProperties props;

    public SecurityHeadersGlobalFilter(GatewaySecurityProperties props) {
        this.props = props;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        exchange.getResponse().beforeCommit(() -> {
            HttpHeaders headers = exchange.getResponse().getHeaders();
            GatewaySecurityProperties.Headers h = props.getHeaders();
            // set (not add) so a downstream-supplied duplicate never doubles the value.
            headers.set("X-Content-Type-Options", "nosniff");
            headers.set("X-Frame-Options", h.getFrameOptions());
            headers.set("Strict-Transport-Security", h.getStrictTransportSecurity());
            headers.set("Content-Security-Policy", h.getContentSecurityPolicy());
            headers.set("Referrer-Policy", h.getReferrerPolicy());
            return Mono.empty();
        });
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
