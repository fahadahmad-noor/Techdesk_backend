package com.techdesk.common.security;

// Interface that consuming services implement to provide permission resolution
public interface PermissionEvaluator {
    boolean hasPermission(String userId, String permission);
}
