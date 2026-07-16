package com.techdesk.common.security;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

// AOP aspect that enforces @RequiresPermission before method execution.
// PermissionEvaluator is optional — only services that implement it and use
// @RequiresPermission need it; other services simply never trigger this advice.
@Aspect
@Component
public class PermissionCheckAspect {

    private static final Logger log = LoggerFactory.getLogger(PermissionCheckAspect.class);

    private final ObjectProvider<PermissionEvaluator> permissionEvaluator;

    public PermissionCheckAspect(ObjectProvider<PermissionEvaluator> permissionEvaluator) {
        this.permissionEvaluator = permissionEvaluator;
    }

    @Around("@annotation(requiresPermission)")
    public Object checkPermission(ProceedingJoinPoint joinPoint,
                                   RequiresPermission requiresPermission) throws Throwable {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) {
            throw new AccessDeniedException("No authenticated user");
        }

        PermissionEvaluator evaluator = permissionEvaluator.getIfAvailable();
        if (evaluator == null) {
            throw new IllegalStateException(
                    "@RequiresPermission used but no PermissionEvaluator bean is configured");
        }

        String userId = auth.getPrincipal().toString();
        String permission = requiresPermission.value();

        if (!evaluator.hasPermission(userId, permission)) {
            log.warn("Permission denied — userId={} required={}", userId, permission);
            throw new AccessDeniedException("Missing permission: " + permission);
        }

        return joinPoint.proceed();
    }
}
