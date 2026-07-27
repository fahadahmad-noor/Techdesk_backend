package com.techdesk.file.config;

import com.techdesk.common.security.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

// Resolves file-service permissions from the user's JWT role claim.
@Component
public class FilePermissionEvaluator implements PermissionEvaluator {

    private static final Set<String> UPLOAD_AND_READ = Set.of("FILE_UPLOAD", "FILE_READ");

    // All roles that can call file endpoints at all; per-file authz is enforced by FileAccessGuard.
    private static final Map<String, Set<String>> ROLE_PERMISSIONS = Map.of(
            "SUPER_ADMIN",   UPLOAD_AND_READ,
            "COMPANY_ADMIN", UPLOAD_AND_READ,
            "IT_MANAGER",    UPLOAD_AND_READ,
            "IT_STAFF",      UPLOAD_AND_READ,
            "EMPLOYEE",      UPLOAD_AND_READ,
            "AUDITOR",       Set.of("FILE_READ")
    );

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
