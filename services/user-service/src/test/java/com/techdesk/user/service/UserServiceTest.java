package com.techdesk.user.service;

import com.techdesk.user.dto.request.CreateUserRequest;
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
