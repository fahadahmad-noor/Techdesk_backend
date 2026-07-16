package com.techdesk.asset.config;

import com.techdesk.common.multitenancy.TenantContext;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Feign configuration for service-to-service calls that bypass the gateway. Propagates
 * the current tenant and the caller's Authorization header so the downstream service can
 * re-establish {@code TenantContext} and its SecurityContext, keeping multi-tenancy and
 * RBAC intact across the internal mesh.
 *
 * <p>Currently used only by asset-service; will be promoted to techdesk-common once a
 * second consumer (gadget-service, Phase 5.2) needs it.
 */
@Configuration
public class InternalServiceClientConfig {

    private static final String TENANT_HEADER = "X-Tenant-ID";
    private static final String SCHEMA_HEADER = "X-Tenant-Schema";
    private static final String AUTH_HEADER = "Authorization";

    @Bean
    public RequestInterceptor tenantPropagationInterceptor() {
        return this::apply;
    }

    private void apply(RequestTemplate template) {
        TenantContext.TenantInfo tenant = TenantContext.get();
        if (tenant != null) {
            template.header(TENANT_HEADER, tenant.tenantId());
            template.header(SCHEMA_HEADER, tenant.schemaName());
        }

        // Forward the caller's bearer token so the downstream principal/role is preserved.
        String authHeader = currentAuthorizationHeader();
        if (authHeader != null) {
            template.header(AUTH_HEADER, authHeader);
        }
    }

    private String currentAuthorizationHeader() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes servletAttrs) {
            return servletAttrs.getRequest().getHeader(AUTH_HEADER);
        }
        return null;
    }
}
