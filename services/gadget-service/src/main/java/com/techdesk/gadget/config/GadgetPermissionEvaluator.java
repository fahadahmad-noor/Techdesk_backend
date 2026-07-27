package com.techdesk.gadget.config;

import com.techdesk.common.security.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Resolves gadget permissions from the user's role claim.
@Component
public class GadgetPermissionEvaluator implements PermissionEvaluator {

    private static final Set<String> ALL_GADGET_PERMS = Set.of(
            "GADGET_REQUEST_CREATE", "GADGET_REQUEST_READ",
            "GADGET_REQUEST_APPROVE", "GADGET_REQUEST_REJECT", "GADGET_REQUEST_ASSIGN");

    private static final Map<String, Set<String>> ROLE_PERMISSIONS = Map.of(
            "SUPER_ADMIN",   ALL_GADGET_PERMS,
            "COMPANY_ADMIN", ALL_GADGET_PERMS,
            "IT_MANAGER",    Set.of("GADGET_REQUEST_READ", "GADGET_REQUEST_APPROVE", "GADGET_REQUEST_REJECT"),
            "IT_STAFF",      Set.of("GADGET_REQUEST_READ", "GADGET_REQUEST_ASSIGN"),
            "EMPLOYEE",      Set.of("GADGET_REQUEST_CREATE", "GADGET_REQUEST_READ"),
            "AUDITOR",       Set.of("GADGET_REQUEST_READ")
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
