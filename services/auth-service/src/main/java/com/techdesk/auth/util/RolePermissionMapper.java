package com.techdesk.auth.util;

import java.util.List;
import java.util.Map;

// Feeds the JWT `permissions` claim. As of this writing, NOTHING actually consumes this claim
// for access control: JwtAuthenticationFilter (techdesk-common) only surfaces the `role` claim
// as a GrantedAuthority, and every service's @RequiresPermission checks go through its own
// hardcoded PermissionEvaluator keyed by role, not this list. Real enforcement lives in:
//   AssetPermissionEvaluator, GadgetPermissionEvaluator, FilePermissionEvaluator,
//   NotificationPermissionEvaluator, RoleBasedPermissionEvaluator (ticket-service),
//   PermissionEvaluatorImpl (user-service, DB-backed via roles/role_permissions).
//
// This map previously used a completely different, fictional vocabulary (MANAGE_USERS,
// VIEW_ALL_TICKETS, etc.) that didn't match any of the above. It's now kept in sync with the
// REAL codes those evaluators actually check, so the claim is at least truthful — a prerequisite
// if this ever becomes the real enforcement source instead of decorative JWT payload.
public final class RolePermissionMapper {

    // Asset (AssetPermissionEvaluator)
    private static final List<String> ASSET_STAFF = List.of(
            "ASSET_CREATE", "ASSET_READ", "ASSET_READ_OWN", "ASSET_UPDATE", "ASSET_ASSIGN", "ASSET_RETURN");
    private static final String ASSET_DELETE = "ASSET_DELETE";

    // Gadget (GadgetPermissionEvaluator)
    private static final List<String> GADGET_ALL = List.of(
            "GADGET_REQUEST_CREATE", "GADGET_REQUEST_READ",
            "GADGET_REQUEST_APPROVE", "GADGET_REQUEST_REJECT", "GADGET_REQUEST_ASSIGN");

    // File (FilePermissionEvaluator) / Notification (NotificationPermissionEvaluator)
    private static final List<String> FILE_UPLOAD_AND_READ = List.of("FILE_UPLOAD", "FILE_READ");
    private static final String NOTIFICATION_READ = "NOTIFICATION_READ";

    // Ticket (RoleBasedPermissionEvaluator)
    private static final List<String> TICKET_ADMIN = List.of(
            "CATEGORY_MANAGE", "PRIORITY_RULE_MANAGE", "TICKET_CREATE", "TICKET_VIEW_ALL",
            "TICKET_UPDATE_STATUS", "TICKET_REASSIGN", "TICKET_COMMENT", "TICKET_COMMENT_INTERNAL");
    private static final List<String> TICKET_STAFF = List.of(
            "TICKET_CREATE", "TICKET_VIEW_ALL", "TICKET_UPDATE_STATUS", "TICKET_COMMENT", "TICKET_COMMENT_INTERNAL");

    // User-service (DB-backed PermissionEvaluatorImpl — codes per the V13 seed catalog)
    private static final List<String> USER_ADMIN = List.of(
            "DEPARTMENT_MANAGE", "ROLE_MANAGE", "USER_CREATE", "USER_VIEW", "USER_UPDATE", "USER_INVITE");

    // sla/report/audit-service use role-based @PreAuthorize, not @RequiresPermission — these
    // codes have no evaluator to check them, kept only as V13-seed-aligned metadata.
    private static final String SLA_MANAGE = "SLA_MANAGE";
    private static final String REPORT_VIEW = "REPORT_VIEW";
    private static final String AUDIT_VIEW = "AUDIT_VIEW";

    private static final Map<String, List<String>> ROLE_PERMISSIONS = Map.of(
        "SUPER_ADMIN", concat(ASSET_STAFF, List.of(ASSET_DELETE), GADGET_ALL, FILE_UPLOAD_AND_READ,
                List.of(NOTIFICATION_READ), TICKET_ADMIN, USER_ADMIN,
                List.of(SLA_MANAGE, REPORT_VIEW, AUDIT_VIEW)),

        "COMPANY_ADMIN", concat(ASSET_STAFF, List.of(ASSET_DELETE), GADGET_ALL, FILE_UPLOAD_AND_READ,
                List.of(NOTIFICATION_READ), TICKET_ADMIN, USER_ADMIN,
                List.of(SLA_MANAGE, REPORT_VIEW)),

        "IT_MANAGER", concat(ASSET_STAFF,
                List.of("GADGET_REQUEST_READ", "GADGET_REQUEST_APPROVE", "GADGET_REQUEST_REJECT"),
                FILE_UPLOAD_AND_READ, List.of(NOTIFICATION_READ), TICKET_ADMIN,
                List.of("USER_VIEW", SLA_MANAGE, REPORT_VIEW)),

        "IT_STAFF", concat(ASSET_STAFF,
                List.of("GADGET_REQUEST_READ", "GADGET_REQUEST_ASSIGN"),
                FILE_UPLOAD_AND_READ, List.of(NOTIFICATION_READ), TICKET_STAFF),

        "EMPLOYEE", concat(List.of("ASSET_READ_OWN"),
                List.of("GADGET_REQUEST_CREATE", "GADGET_REQUEST_READ"),
                FILE_UPLOAD_AND_READ, List.of(NOTIFICATION_READ),
                List.of("TICKET_CREATE", "TICKET_VIEW_OWN", "TICKET_COMMENT")),

        "AUDITOR", concat(List.of("ASSET_READ", "ASSET_READ_OWN"),
                List.of("GADGET_REQUEST_READ"), List.of("FILE_READ"),
                List.of("TICKET_VIEW_ALL", "USER_VIEW", AUDIT_VIEW, REPORT_VIEW))
    );

    @SafeVarargs
    private static List<String> concat(List<String>... parts) {
        return java.util.Arrays.stream(parts).flatMap(List::stream).distinct().toList();
    }

    private RolePermissionMapper() {}

    public static List<String> getPermissions(String role) {
        return ROLE_PERMISSIONS.getOrDefault(role, List.of());
    }
}
