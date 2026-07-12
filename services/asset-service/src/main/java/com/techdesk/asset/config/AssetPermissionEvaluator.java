package com.techdesk.asset.config;

import com.techdesk.common.security.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * Resolves asset-service permissions from the JWT role claim held in the SecurityContext
 * (set by {@code JwtAuthenticationFilter} in techdesk-common). This is the service-layer
 * (AOP) tier of the platform's three-layer RBAC (gateway → AOP → RLS).
 *
 * <p>Role→permission mapping is kept in-code here — the same convention ticket-service's
 * {@code RoleBasedPermissionEvaluator} uses — rather than a DB lookup, because these are
 * static role capabilities seeded per the roadmap's RBAC model.
 */
@Component
public class AssetPermissionEvaluator implements PermissionEvaluator {

    private static final Set<String> STAFF_ASSET_PERMS = Set.of(
            "ASSET_CREATE", "ASSET_READ", "ASSET_UPDATE", "ASSET_ASSIGN", "ASSET_RETURN");

    private static final Map<String, Set<String>> ROLE_PERMISSIONS = Map.of(
            "SUPER_ADMIN",   union(STAFF_ASSET_PERMS, Set.of("ASSET_DELETE")),
            "COMPANY_ADMIN", union(STAFF_ASSET_PERMS, Set.of("ASSET_DELETE")),
            "IT_MANAGER",    STAFF_ASSET_PERMS,
            "IT_STAFF",      STAFF_ASSET_PERMS,
            // Employees may read only their own assigned assets (scoped read handled in-service).
            "EMPLOYEE",      Set.of("ASSET_READ"),
            "AUDITOR",       Set.of("ASSET_READ")
    );

    private static Set<String> union(Set<String> a, Set<String> b) {
        return java.util.stream.Stream.concat(a.stream(), b.stream())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @Override
    public boolean hasPermission(String userId, String permission) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;

        // JwtAuthenticationFilter stores authorities as "ROLE_<roleName>"
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring(5))
                .anyMatch(role -> ROLE_PERMISSIONS.getOrDefault(role, Set.of()).contains(permission));
    }
}
