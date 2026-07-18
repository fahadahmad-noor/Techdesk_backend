package com.techdesk.notification.config;

import com.techdesk.common.multitenancy.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Guarantees TenantContext is cleared after every request — prevents ThreadLocal leaks on the
// pooled Tomcat threads (important now that the internal endpoint may set it from a header).
@Component
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new TenantCleanupInterceptor());
    }

    static class TenantCleanupInterceptor implements HandlerInterceptor {
        @Override
        public void afterCompletion(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull Object handler,
                                    Exception ex) {
            TenantContext.clear();
        }
    }
}
