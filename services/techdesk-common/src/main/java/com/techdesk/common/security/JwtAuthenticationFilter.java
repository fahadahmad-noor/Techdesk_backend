package com.techdesk.common.security;

import com.techdesk.common.multitenancy.TenantContext;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

// Validates Bearer JWT, hydrates SecurityContext, and sets TenantContext in one pass.
// Intentionally NOT a @Component: Spring Boot auto-registers any Filter bean as a global
// servlet filter (causing double execution alongside the manual addFilterBefore wiring) and
// @WebMvcTest slices always include Filter beans regardless of basePackages scoping, dragging
// in JwtUtil as an unsatisfied dependency in unrelated controller slice tests. Each consuming
// service instead declares this as an explicit @Bean in its own SecurityConfig.
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String BEARER = "Bearer ";

    private final JwtUtil jwtUtil;

    public JwtAuthenticationFilter(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");

        if (header == null || !header.startsWith(BEARER)) {
            chain.doFilter(request, response);
            return;
        }

        String token = header.substring(BEARER.length());

        try {
            // Reject refresh tokens — they must never be used for API access
            String tokenType = jwtUtil.extractType(token);
            if ("refresh".equals(tokenType)) {
                log.warn("Refresh token rejected — use /api/auth/refresh-token");
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Refresh tokens are not accepted here");
                return;
            }

            String userId   = jwtUtil.extractUserId(token);
            String role     = jwtUtil.extractRole(token);
            String tenantId = jwtUtil.extractTenantId(token);

            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))
            );
            SecurityContextHolder.getContext().setAuthentication(auth);

            // Set TenantContext before the first Hibernate session opens
            TenantContext.set(new TenantContext.TenantInfo(tenantId, tenantId));
            log.debug("Authenticated userId={} role={} tenant={}", userId, role, tenantId);

        } catch (JwtException ex) {
            log.warn("Invalid JWT: {}", ex.getMessage());
        }

        chain.doFilter(request, response);
    }
}
