package com.techdesk.user.exception;

/**
 * Thrown when an attempt is made to assign a role that must never be granted through the tenant
 * user-management API (Phase 6.4 review — privilege-escalation fix). SUPER_ADMIN is a platform
 * role living in public.super_admins; it can never be assigned to a tenant user.
 */
public class ForbiddenRoleAssignmentException extends RuntimeException {
    public ForbiddenRoleAssignmentException(String roleName) {
        super("Role '" + roleName + "' cannot be assigned to a tenant user");
    }
}
