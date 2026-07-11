package com.techdesk.user.service;

import com.techdesk.user.dto.response.RoleResponse;
import com.techdesk.user.exception.RoleNotFoundException;
import com.techdesk.user.repository.PermissionRepository;
import com.techdesk.user.repository.RoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class RolePermissionService {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;

    public RolePermissionService(RoleRepository roleRepository,
                                 PermissionRepository permissionRepository) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
    }

    public List<RoleResponse> listRoles() {
        return roleRepository.findAll().stream()
                .map(RoleResponse::from)
                .toList();
    }

    @Transactional
    public RoleResponse updateRolePermissions(UUID roleId, Set<UUID> permissionIds) {
        var role = roleRepository.findById(roleId)
                .orElseThrow(() -> new RoleNotFoundException(roleId));

        var newPermissions = permissionRepository.findAllById(permissionIds);
        role.getPermissions().clear();
        role.getPermissions().addAll(newPermissions);

        return RoleResponse.from(roleRepository.save(role));
    }
}
