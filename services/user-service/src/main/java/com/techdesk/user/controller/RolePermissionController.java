package com.techdesk.user.controller;

import com.techdesk.common.security.RequiresPermission;
import com.techdesk.user.dto.response.RoleResponse;
import com.techdesk.user.service.RolePermissionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/roles")
public class RolePermissionController {

    private final RolePermissionService rolePermissionService;

    public RolePermissionController(RolePermissionService rolePermissionService) {
        this.rolePermissionService = rolePermissionService;
    }

    @GetMapping
    public ResponseEntity<List<RoleResponse>> listRoles() {
        return ResponseEntity.ok(rolePermissionService.listRoles());
    }

    @PutMapping("/{roleId}/permissions")
    @RequiresPermission("ROLE_MANAGE")
    public ResponseEntity<RoleResponse> updatePermissions(@PathVariable UUID roleId,
                                                          @RequestBody Set<UUID> permissionIds) {
        return ResponseEntity.ok(rolePermissionService.updateRolePermissions(roleId, permissionIds));
    }
}
