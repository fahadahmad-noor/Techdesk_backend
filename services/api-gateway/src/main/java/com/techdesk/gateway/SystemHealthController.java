package com.techdesk.gateway;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.ReactiveDiscoveryClient;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Super-Admin system health overview (roadmap 6.6): fans out to every discovered service's
 * /actuator/health and aggregates the results into one response.
 * <p>
 * This controller is served by the gateway itself, so it is NOT covered by the gateway's
 * {@link JwtRoleAuthorizationFilter} (global filters only run for proxied routes) — it therefore
 * performs the same signature verification + SUPER_ADMIN check locally.
 */
@RestController
@RequestMapping("/api/system")
public class SystemHealthController {

    private static final Duration PROBE_TIMEOUT = Duration.ofSeconds(3);

    private final ReactiveDiscoveryClient discoveryClient;
    private final WebClient webClient;
    private final SecretKey signingKey;

    public SystemHealthController(ReactiveDiscoveryClient discoveryClient,
                                  WebClient.Builder webClientBuilder,
                                  @Value("${jwt.secret}") String secret) {
        this.discoveryClient = discoveryClient;
        this.webClient = webClientBuilder.build();
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public record ServiceHealth(String service, String status, int instances) {}

    public record SystemHealthResponse(String overall, LocalDateTime checkedAt, List<ServiceHealth> services) {}

    @GetMapping("/health")
    public Mono<SystemHealthResponse> health(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authHeader) {
        requireSuperAdmin(authHeader);

        return discoveryClient.getServices()
                .filter(name -> !"api-gateway".equalsIgnoreCase(name))
                .flatMap(this::probeService)
                .collectSortedList((a, b) -> a.service().compareTo(b.service()))
                .map(services -> {
                    boolean allUp = services.stream().allMatch(s -> "UP".equals(s.status()));
                    boolean anyUp = services.stream().anyMatch(s -> "UP".equals(s.status()));
                    String overall = allUp ? "UP" : anyUp ? "DEGRADED" : "DOWN";
                    return new SystemHealthResponse(overall, LocalDateTime.now(), services);
                });
    }

    private Mono<ServiceHealth> probeService(String serviceName) {
        return discoveryClient.getInstances(serviceName)
                .collectList()
                .flatMap(instances -> {
                    if (instances.isEmpty()) {
                        return Mono.just(new ServiceHealth(serviceName, "NO_INSTANCES", 0));
                    }
                    ServiceInstance first = instances.get(0);
                    return webClient.get()
                            .uri(first.getUri() + "/actuator/health")
                            .retrieve()
                            .bodyToMono(Map.class)
                            .timeout(PROBE_TIMEOUT)
                            .map(body -> new ServiceHealth(
                                    serviceName,
                                    String.valueOf(body.getOrDefault("status", "UNKNOWN")),
                                    instances.size()))
                            .onErrorReturn(new ServiceHealth(serviceName, "UNREACHABLE", instances.size()));
                });
    }

    private void requireSuperAdmin(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing bearer token");
        }
        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(authHeader.substring(7))
                    .getPayload();
        } catch (JwtException | IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired token");
        }
        if (!"SUPER_ADMIN".equals(claims.get("role", String.class))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "SUPER_ADMIN role required");
        }
    }
}
