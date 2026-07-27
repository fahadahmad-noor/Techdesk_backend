package com.techdesk.asset.config;

import com.techdesk.common.security.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

// Resolves asset-service permissions from the JWT role claim.
@Component
public class AssetPermissionEvaluator implements PermissionEvaluator {

    // ASSET_READ      = tenant-wide read (list / get-by-id / assignment history).
    // ASSET_READ_OWN  = read only the caller's own assigned assets (GET /api/assets/mine).
    private static final Set<String> STAFF_ASSET_PERMS = Set.of(
            "ASSET_CREATE", "ASSET_READ", "ASSET_READ_OWN", "ASSET_UPDATE", "ASSET_ASSIGN", "ASSET_RETURN");

    private static final Map<String, Set<String>> ROLE_PERMISSIONS = Map.of(
            "SUPER_ADMIN",   union(STAFF_ASSET_PERMS, Set.of("ASSET_DELETE")),
            "COMPANY_ADMIN", union(STAFF_ASSET_PERMS, Set.of("ASSET_DELETE")),
            "IT_MANAGER",    STAFF_ASSET_PERMS,
            "IT_STAFF",      STAFF_ASSET_PERMS,
            // FIX (Phase 6.4 review): employees may read ONLY their own assigned assets — never
            // the whole tenant inventory or other employees' assignment history. So they get
            // ASSET_READ_OWN (backs /mine) but NOT tenant-wide ASSET_READ.
            "EMPLOYEE",      Set.of("ASSET_READ_OWN"),
            // Auditor is a compliance oversight role — full tenant-wide read is by design.
            "AUDITOR",       Set.of("ASSET_READ", "ASSET_READ_OWN")
    );

    private static Set<String> union(Set<String> a, Set<String> b) {
        return java.util.stream.Stream.concat(a.stream(), b.stream())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @Override
    public boolean hasPermission(String userId, String permission) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;

        // Authorities are stored as "ROLE_<roleName>"
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring(5))
                .anyMatch(role -> ROLE_PERMISSIONS.getOrDefault(role, Set.of()).contains(permission));
    }
}
