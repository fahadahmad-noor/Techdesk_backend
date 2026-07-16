package com.techdesk.user.service;

import com.techdesk.common.security.PermissionEvaluator;
import com.techdesk.user.entity.UserPermission;
import com.techdesk.user.repository.RoleRepository;
import com.techdesk.user.repository.UserPermissionRepository;
import com.techdesk.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

// Implements the SPI from techdesk-common — resolves effective permissions for AOP enforcement
@Service
@Transactional(readOnly = true)
public class PermissionEvaluatorImpl implements PermissionEvaluator {

    private final UserRepository userRepository;
    private final UserPermissionRepository userPermissionRepository;

    public PermissionEvaluatorImpl(UserRepository userRepository,
                                   UserPermissionRepository userPermissionRepository) {
        this.userRepository = userRepository;
        this.userPermissionRepository = userPermissionRepository;
    }

    @Override
    public boolean hasPermission(String userId, String permission) {
        return getEffectivePermissions(UUID.fromString(userId)).contains(permission);
    }

    // Flattened effective permission set: role-level grants with per-user overrides applied
    // (explicit deny always wins over a role grant). Backs GET /api/users/{id}/permissions.
    public Set<String> getEffectivePermissions(UUID userId) {
        Set<String> allowed = new HashSet<>();
        userRepository.findById(userId).ifPresent(user -> {
            if (user.getRoleEntity() != null) {
                user.getRoleEntity().getPermissions()
                        .forEach(p -> allowed.add(p.getCode()));
            }
        });

        for (UserPermission override : userPermissionRepository.findByUserId(userId)) {
            String code = override.getPermission().getCode();
            if (override.isGranted()) {
                allowed.add(code);
            } else {
                allowed.remove(code);  // explicit deny
            }
        }

        return allowed;
    }
}
