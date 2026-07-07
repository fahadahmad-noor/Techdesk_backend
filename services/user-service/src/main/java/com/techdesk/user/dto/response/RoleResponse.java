package com.techdesk.user.dto.response;

import com.techdesk.user.entity.Permission;
import com.techdesk.user.entity.Role;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record RoleResponse(UUID id, String name, String description, Set<String> permissions) {
    public static RoleResponse from(Role r) {
        Set<String> codes = r.getPermissions().stream()
                .map(Permission::getCode)
                .collect(Collectors.toSet());
        return new RoleResponse(r.getId(), r.getName(), r.getDescription(), codes);
    }
}
