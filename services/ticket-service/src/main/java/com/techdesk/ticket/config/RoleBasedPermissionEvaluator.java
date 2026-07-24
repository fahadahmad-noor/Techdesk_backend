package com.techdesk.ticket.config;

import com.techdesk.common.security.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * Resolves permissions for the ticket-service by deriving them from the JWT role claim
 * stored in the SecurityContext (set by JwtAuthenticationFilter from techdesk-common).
 *
 * <p>ticket-service does not own the users table's permission overrides — those live in
 * user-service. For ticket-service, role-level permissions (seeded in V13) are sufficient
 * since the AOP check here is the second of three layers (gateway is first, RLS is third).
 */
@Component
public class RoleBasedPermissionEvaluator implements PermissionEvaluator {

    /** Matches the V13 role→permission seed data. */
    private static final Map<String, Set<String>> ROLE_PERMISSIONS = Map.of(
            "SUPER_ADMIN",   Set.of("CATEGORY_MANAGE", "PRIORITY_RULE_MANAGE",
                                    "TICKET_CREATE", "TICKET_VIEW_ALL", "TICKET_UPDATE_STATUS",
                                    "TICKET_REASSIGN", "TICKET_COMMENT", "TICKET_COMMENT_INTERNAL"),
            "COMPANY_ADMIN", Set.of("CATEGORY_MANAGE", "PRIORITY_RULE_MANAGE",
                                    "TICKET_CREATE", "TICKET_VIEW_ALL", "TICKET_UPDATE_STATUS",
                                    "TICKET_REASSIGN", "TICKET_COMMENT", "TICKET_COMMENT_INTERNAL"),
            "IT_MANAGER",    Set.of("CATEGORY_MANAGE", "PRIORITY_RULE_MANAGE",
                                    "TICKET_CREATE", "TICKET_VIEW_ALL", "TICKET_UPDATE_STATUS",
                                    "TICKET_REASSIGN", "TICKET_COMMENT", "TICKET_COMMENT_INTERNAL"),
            "IT_STAFF",      Set.of("TICKET_CREATE", "TICKET_VIEW_ALL", "TICKET_UPDATE_STATUS",
                                    "TICKET_COMMENT", "TICKET_COMMENT_INTERNAL"),
            // TICKET_UPDATE_STATUS is required here even though EMPLOYEE is otherwise read/comment-
            // only: TicketStatusMachine.java explicitly allows EMPLOYEE to transition RESOLVED ->
            // CLOSED (confirm the fix) and RESOLVED -> REOPENED (reject it) — the documented ticket
            // lifecycle depends on the reporter being able to do this themselves. Without this grant
            // the permission check blocks the call before the state machine (which already restricts
            // employees to just those two transitions) is ever consulted — no employee could ever
            // close or reopen their own ticket. Found by the demo-tenant seed script hitting a 403.
            "EMPLOYEE",      Set.of("TICKET_CREATE", "TICKET_VIEW_OWN", "TICKET_COMMENT", "TICKET_UPDATE_STATUS"),
            "AUDITOR",       Set.of("TICKET_VIEW_ALL")
    );

    @Override
    public boolean hasPermission(String userId, String permission) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;

        // JwtAuthenticationFilter sets authority as "ROLE_<roleName>"
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring(5)) // strip "ROLE_"
                .anyMatch(role -> {
                    Set<String> perms = ROLE_PERMISSIONS.getOrDefault(role, Set.of());
                    return perms.contains(permission);
                });
    }
}
