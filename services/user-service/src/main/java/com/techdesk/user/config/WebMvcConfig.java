package com.techdesk.user.config;

import com.techdesk.common.multitenancy.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Clears TenantContext after every request — prevents ThreadLocal leaks in the thread pool.
// Also resolves TenantContext from X-Tenant-ID for unauthenticated requests (accept-invite)
// where JwtAuthenticationFilter has no token to derive it from.
@Component
public class WebMvcConfig implements WebMvcConfigurer {

    private final JdbcTemplate jdbcTemplate;

    public WebMvcConfig(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new PublicTenantResolvingInterceptor(jdbcTemplate));
        registry.addInterceptor(new TenantCleanupInterceptor());
    }

    static class TenantCleanupInterceptor implements HandlerInterceptor {
        @Override
        public void afterCompletion(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull Object handler, Exception ex) {
            TenantContext.clear();
        }
    }
}
