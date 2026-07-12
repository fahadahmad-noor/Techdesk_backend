package com.techdesk.user.config;

import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.user.exception.TenantNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;
import java.util.Map;

/**
 * Resolves TenantContext from the X-Tenant-ID header (forwarded by the gateway from the
 * subdomain) for requests that arrive with NO JWT yet — e.g. POST /api/users/accept-invite,
 * where JwtAuthenticationFilter has nothing to parse. Only acts when TenantContext isn't
 * already set, so it never overrides the JWT-derived context on normal authenticated calls.
 * <p>
 * Deliberately uses a plain {@link JdbcTemplate} against the raw DataSource rather than a JPA
 * repository: going through Hibernate's tenant-routed session here would hit
 * {@code TenantIsolationGuard} with no TenantContext set yet — exactly the chicken-and-egg
 * problem this class exists to solve. A JdbcTemplate query is not intercepted by that guard
 * at all, and the query text is fully schema-qualified ("public.tenants") regardless of
 * whatever the connection's search_path happens to be, so this is safe.
 */
public class PublicTenantResolvingInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(PublicTenantResolvingInterceptor.class);
    private static final String TENANT_HEADER = "X-Tenant-ID";

    private final JdbcTemplate jdbcTemplate;

    public PublicTenantResolvingInterceptor(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request,
                             @NonNull HttpServletResponse response,
                             @NonNull Object handler) {
        if (TenantContext.get() != null) {
            return true; // already resolved via JWT — don't touch it
        }

        String tenantIdentifier = request.getHeader(TENANT_HEADER);
        if (tenantIdentifier == null || tenantIdentifier.isBlank()) {
            return true; // no header — endpoint may not need tenant context at all
        }

        Map<String, Object> tenant = findBySchemaName(tenantIdentifier);
        if (tenant == null) {
            String derived = "tenant_" + tenantIdentifier.toLowerCase().replace("-", "_");
            tenant = findBySchemaName(derived);
        }

        if (tenant == null) {
            throw new TenantNotFoundException("Tenant not found for identifier: " + tenantIdentifier);
        }
        if (!"ACTIVE".equals(tenant.get("status"))) {
            throw new TenantNotFoundException("Tenant is not active: " + tenantIdentifier);
        }

        String schemaName = (String) tenant.get("schema_name");
        TenantContext.set(new TenantContext.TenantInfo(schemaName, schemaName));
        log.debug("Resolved tenant '{}' -> schema '{}' for unauthenticated request", tenantIdentifier, schemaName);
        return true;
    }

    private Map<String, Object> findBySchemaName(String schemaName) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT schema_name, status FROM public.tenants WHERE schema_name = ?", schemaName);
        return rows.isEmpty() ? null : rows.get(0);
    }
}
