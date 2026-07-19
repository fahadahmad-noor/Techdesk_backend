package com.techdesk.notification.config;

import com.techdesk.common.security.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Resolves notification permissions from the authenticated role. Every authenticated
 * user may read (and mark read) their OWN notifications — the service layer already
 * scopes queries by the caller's userId, so no per-role distinction is needed here.
 * Without this bean, @RequiresPermission throws IllegalStateException (HTTP 500).
 */
@Component
public class NotificationPermissionEvaluator implements PermissionEvaluator {

    private static final Set<String> GRANTED = Set.of("NOTIFICATION_READ");

    @Override
    public boolean hasPermission(String userId, String permission) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && GRANTED.contains(permission);
    }
}
