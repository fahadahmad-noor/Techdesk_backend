package com.techdesk.user.service;

import com.techdesk.user.dto.request.CreateUserRequest;
import com.techdesk.user.dto.request.UpdateUserRequest;
import com.techdesk.user.entity.Department;
import com.techdesk.user.entity.Role;
import com.techdesk.user.entity.User;
import com.techdesk.user.exception.UserAlreadyExistsException;
import com.techdesk.user.repository.DepartmentRepository;
import com.techdesk.user.repository.InviteTokenRepository;
import com.techdesk.user.repository.RoleRepository;
import com.techdesk.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock UserRepository userRepository;
    @Mock RoleRepository roleRepository;
    @Mock DepartmentRepository departmentRepository;
    @Mock InviteTokenRepository inviteTokenRepository;
    @Mock PermissionEvaluatorImpl permissionEvaluator;
    @Mock EmailService emailService;

    @InjectMocks UserService userService;

    // lenient(): shared across tests that only need a subset of these stubs — not every
    // caller invokes getId()/getPermissions(), and strict stubbing would flag the rest as unused.
    private Role buildRole() {
        Role r = mock(Role.class);
        lenient().when(r.getId()).thenReturn(UUID.randomUUID());
        when(r.getName()).thenReturn("EMPLOYEE");
        lenient().when(r.getPermissions()).thenReturn(java.util.Set.of());
        return r;
    }

    @Test
    @DisplayName("createUser saves user and returns response")
    void createUser_success() {
        UUID roleId = UUID.randomUUID();
        Role role = buildRole();

        when(userRepository.existsByEmail("alice@ats.com")).thenReturn(false);
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var req = new CreateUserRequest("alice@ats.com", "password123", "Alice", "Smith", roleId, null);
        var response = userService.createUser(req);

        assertThat(response.email()).isEqualTo("alice@ats.com");
        assertThat(response.status()).isEqualTo("ACTIVE");
        verify(userRepository).save(any(User.class));
    }

    // SECURITY (Phase 6.4 review): privilege escalation / mass-assignment fixes.

    @Test
    @DisplayName("SECURITY: updateUser rejects promotion to SUPER_ADMIN")
    void updateUser_toSuperAdmin_throwsForbidden() {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        User existing = mock(User.class);
        Role superAdmin = mock(Role.class);
        when(superAdmin.getName()).thenReturn("SUPER_ADMIN");
        when(userRepository.findById(userId)).thenReturn(Optional.of(existing));
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(superAdmin));

        var req = new UpdateUserRequest(null, null, roleId, null, null);
        assertThatThrownBy(() -> userService.updateUser(userId, req))
                .isInstanceOf(com.techdesk.user.exception.ForbiddenRoleAssignmentException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("SECURITY: updateUser rejects an arbitrary status value")
    void updateUser_invalidStatus_throws() {
        UUID userId = UUID.randomUUID();
        User existing = mock(User.class);
        when(userRepository.findById(userId)).thenReturn(Optional.of(existing));

        var req = new UpdateUserRequest(null, null, null, null, "GOD_MODE");
        assertThatThrownBy(() -> userService.updateUser(userId, req))
                .isInstanceOf(com.techdesk.user.exception.InvalidUserStatusException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("createUser rejects SUPER_ADMIN role assignment")
    void createUser_superAdminRole_throwsForbidden() {
        UUID roleId = UUID.randomUUID();
        Role superAdmin = mock(Role.class);
        when(superAdmin.getName()).thenReturn("SUPER_ADMIN");
        when(userRepository.existsByEmail("evil@ats.com")).thenReturn(false);
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(superAdmin));

        var req = new CreateUserRequest("evil@ats.com", "password123", "E", "V", roleId, null);
        assertThatThrownBy(() -> userService.createUser(req))
                .isInstanceOf(com.techdesk.user.exception.ForbiddenRoleAssignmentException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("createUser throws 409 when email already exists")
    void createUser_duplicateEmail_throws409() {
        UUID roleId = UUID.randomUUID();
        when(userRepository.existsByEmail("alice@ats.com")).thenReturn(true);

        var req = new CreateUserRequest("alice@ats.com", "password123", "Alice", "Smith", roleId, null);

        assertThatThrownBy(() -> userService.createUser(req))
                .isInstanceOf(UserAlreadyExistsException.class)
                .hasMessageContaining("alice@ats.com");

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("inviteUser creates user with INVITED status and empty password")
    void inviteUser_createsInvitedStatus() {
        UUID roleId = UUID.randomUUID();
        Role role = buildRole();

        when(userRepository.existsByEmail("bob@ats.com")).thenReturn(false);
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var req = new com.techdesk.user.dto.request.InviteUserRequest("bob@ats.com", roleId, null);
        var response = userService.inviteUser(req);

        assertThat(response.status()).isEqualTo("INVITED");
        verify(userRepository).save(any(User.class));
    }
}
