package com.techdesk.user.service;

import com.techdesk.user.entity.Permission;
import com.techdesk.user.entity.Role;
import com.techdesk.user.entity.User;
import com.techdesk.user.entity.UserPermission;
import com.techdesk.user.entity.UserPermissionId;
import com.techdesk.user.repository.UserPermissionRepository;
import com.techdesk.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PermissionEvaluatorTest {

    @Mock UserRepository userRepository;
    @Mock UserPermissionRepository userPermissionRepository;

    @InjectMocks PermissionEvaluatorImpl evaluator;

    @Test
    @DisplayName("Returns true when role grants the permission and no override exists")
    void roleGrantAllows() {
        UUID userId = UUID.randomUUID();
        var perm = mock(Permission.class);
        when(perm.getCode()).thenReturn("TICKET_CREATE");

        var role = mock(Role.class);
        when(role.getPermissions()).thenReturn(Set.of(perm));

        var user = mock(User.class);
        when(user.getRoleEntity()).thenReturn(role);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userPermissionRepository.findByUserId(userId)).thenReturn(List.of());

        assertThat(evaluator.hasPermission(userId.toString(), "TICKET_CREATE")).isTrue();
    }

    @Test
    @DisplayName("Explicit deny override removes role-granted permission")
    void denyOverrideRemovesRoleGrant() {
        UUID userId = UUID.randomUUID();
        UUID permId = UUID.randomUUID();

        var perm = mock(Permission.class);
        when(perm.getCode()).thenReturn("TICKET_CREATE");
        when(perm.getId()).thenReturn(permId);

        var role = mock(Role.class);
        when(role.getPermissions()).thenReturn(Set.of(perm));

        var user = mock(User.class);
        when(user.getId()).thenReturn(userId);
        when(user.getRoleEntity()).thenReturn(role);

        // User-level explicit deny
        var override = mock(UserPermission.class);
        when(override.isGranted()).thenReturn(false);
        when(override.getPermission()).thenReturn(perm);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userPermissionRepository.findByUserId(userId)).thenReturn(List.of(override));

        assertThat(evaluator.hasPermission(userId.toString(), "TICKET_CREATE")).isFalse();
    }

    @Test
    @DisplayName("Returns false when permission not in role and no user-level grant exists")
    void noPermission_returnsFalse() {
        UUID userId = UUID.randomUUID();
        var role = mock(Role.class);
        when(role.getPermissions()).thenReturn(Set.of());

        var user = mock(User.class);
        when(user.getRoleEntity()).thenReturn(role);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userPermissionRepository.findByUserId(userId)).thenReturn(List.of());

        assertThat(evaluator.hasPermission(userId.toString(), "TICKET_VIEW_ALL")).isFalse();
    }
}
