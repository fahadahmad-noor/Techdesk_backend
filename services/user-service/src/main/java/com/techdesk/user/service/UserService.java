package com.techdesk.user.service;

import com.techdesk.user.dto.request.AcceptInviteRequest;
import com.techdesk.user.dto.request.CreateUserRequest;
import com.techdesk.user.dto.request.InviteUserRequest;
import com.techdesk.user.dto.request.UpdateUserRequest;
import com.techdesk.user.dto.response.UserResponse;
import com.techdesk.user.entity.InviteToken;
import com.techdesk.user.entity.User;
import com.techdesk.user.exception.DepartmentNotFoundException;
import com.techdesk.user.exception.ForbiddenRoleAssignmentException;
import com.techdesk.user.exception.InvalidInviteTokenException;
import com.techdesk.user.exception.InvalidUserStatusException;
import com.techdesk.user.exception.RoleNotFoundException;
import com.techdesk.user.exception.UserAlreadyExistsException;
import com.techdesk.user.exception.UserNotFoundException;
import com.techdesk.user.repository.DepartmentRepository;
import com.techdesk.user.repository.InviteTokenRepository;
import com.techdesk.user.repository.RoleRepository;
import com.techdesk.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    // Invite links are valid for 7 days before the recipient must be re-invited
    private static final long INVITE_TOKEN_TTL_DAYS = 7;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final InviteTokenRepository inviteTokenRepository;
    private final PermissionEvaluatorImpl permissionEvaluator;
    private final EmailService emailService;
    // BCrypt cost factor 12 per project security guidelines (matches auth-service/tenant-service)
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);

    public UserService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       DepartmentRepository departmentRepository,
                       InviteTokenRepository inviteTokenRepository,
                       PermissionEvaluatorImpl permissionEvaluator,
                       EmailService emailService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.departmentRepository = departmentRepository;
        this.inviteTokenRepository = inviteTokenRepository;
        this.permissionEvaluator = permissionEvaluator;
        this.emailService = emailService;
    }

    // Roles that must never be granted to a tenant user through this API. SUPER_ADMIN is a
    // platform-level identity stored in public.super_admins, not a tenant role — assigning it here
    // would be a privilege escalation (a COMPANY_ADMIN promoting anyone, incl. themselves).
    private static final Set<String> NON_ASSIGNABLE_ROLES = Set.of("SUPER_ADMIN");

    // Statuses an administrator may set on a user. Guards against arbitrary status injection.
    private static final Set<String> ASSIGNABLE_STATUSES = Set.of("ACTIVE", "INACTIVE", "SUSPENDED");

    public UserResponse createUser(CreateUserRequest req) {
        if (userRepository.existsByEmail(req.email())) {
            throw new UserAlreadyExistsException(req.email());
        }

        var role = roleRepository.findById(req.roleId())
                .orElseThrow(() -> new RoleNotFoundException(req.roleId()));
        assertAssignableRole(role);

        var dept = req.departmentId() != null
                ? departmentRepository.findById(req.departmentId())
                        .orElseThrow(() -> new DepartmentNotFoundException(req.departmentId()))
                : null;

        var user = new User(
                UUID.randomUUID(),
                req.email(),
                passwordEncoder.encode(req.password()),
                req.firstName(),
                req.lastName(),
                "ACTIVE",
                role,
                dept
        );

        user.setMustChangePassword(true);
        var saved = userRepository.save(user);
        log.info("Created user id={} email={}", saved.getId(), saved.getEmail());
        return UserResponse.from(saved);
    }

    public UserResponse inviteUser(InviteUserRequest req) {
        if (userRepository.existsByEmail(req.email())) {
            throw new UserAlreadyExistsException(req.email());
        }

        var role = roleRepository.findById(req.roleId())
                .orElseThrow(() -> new RoleNotFoundException(req.roleId()));
        assertAssignableRole(role);

        var dept = req.departmentId() != null
                ? departmentRepository.findById(req.departmentId())
                        .orElseThrow(() -> new DepartmentNotFoundException(req.departmentId()))
                : null;

        // INVITED status — no password yet, set via POST /api/users/accept-invite
        var user = new User(
                UUID.randomUUID(),
                req.email(),
                "",  // empty — must be set via accept-invite flow
                "",
                "",
                "INVITED",
                role,
                dept
        );

        var saved = userRepository.save(user);

        UUID token = UUID.randomUUID();
        inviteTokenRepository.save(new InviteToken(token, saved.getId(),
                LocalDateTime.now().plusDays(INVITE_TOKEN_TTL_DAYS)));
        emailService.sendInviteEmail(saved.getEmail(), token);

        log.info("Invited user id={} email={}", saved.getId(), saved.getEmail());
        return UserResponse.from(saved);
    }

    // Validates the invite token, completes the user's profile, sets their password, and activates them.
    public UserResponse acceptInvite(AcceptInviteRequest req) {
        InviteToken inviteToken = inviteTokenRepository.findById(req.token())
                .orElseThrow(() -> new InvalidInviteTokenException("Invite token not found"));

        if (inviteToken.isUsed()) {
            throw new InvalidInviteTokenException("Invite token has already been used");
        }
        if (inviteToken.isExpired()) {
            throw new InvalidInviteTokenException("Invite token has expired");
        }

        var user = userRepository.findById(inviteToken.getUserId())
                .orElseThrow(() -> new UserNotFoundException(inviteToken.getUserId()));

        if (!"INVITED".equals(user.getStatus())) {
            throw new InvalidInviteTokenException("This account has already been activated");
        }

        user.setFirstName(req.firstName());
        user.setLastName(req.lastName());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setStatus("ACTIVE");
        var saved = userRepository.save(user);

        inviteToken.markUsed();
        inviteTokenRepository.save(inviteToken);

        log.info("Invite accepted, user activated id={} email={}", saved.getId(), saved.getEmail());
        return UserResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(UUID id) {
        return UserResponse.from(userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id)));
    }

    // Flattened effective permissions (role grants + per-user overrides) for GET /api/users/{id}/permissions.
    @Transactional(readOnly = true)
    public Set<String> getEffectivePermissions(UUID id) {
        if (!userRepository.existsById(id)) {
            throw new UserNotFoundException(id);
        }
        return permissionEvaluator.getEffectivePermissions(id);
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> listUsers(String status, UUID roleId, UUID departmentId, Pageable pageable) {
        return userRepository.findByFilters(status, roleId, departmentId, pageable)
                .map(UserResponse::from);
    }

    public UserResponse updateUser(UUID id, UpdateUserRequest req) {
        var user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));

        if (req.firstName() != null) user.setFirstName(req.firstName());
        if (req.lastName() != null)  user.setLastName(req.lastName());
        if (req.status() != null) {
            assertValidStatus(req.status());
            user.setStatus(req.status());
        }

        if (req.roleId() != null) {
            var role = roleRepository.findById(req.roleId())
                    .orElseThrow(() -> new RoleNotFoundException(req.roleId()));
            assertAssignableRole(role);
            user.setRoleEntity(role);
        }

        if (req.departmentId() != null) {
            var dept = departmentRepository.findById(req.departmentId())
                    .orElseThrow(() -> new DepartmentNotFoundException(req.departmentId()));
            user.setDepartment(dept);
        }

        log.info("Updated user id={}", id);
        return UserResponse.from(userRepository.save(user));
    }

    // Rejects assignment of platform-only roles (e.g. SUPER_ADMIN) to a tenant user.
    private void assertAssignableRole(com.techdesk.user.entity.Role role) {
        if (role != null && role.getName() != null
                && NON_ASSIGNABLE_ROLES.contains(role.getName().toUpperCase())) {
            throw new ForbiddenRoleAssignmentException(role.getName());
        }
    }

    // Rejects status values outside the permitted set.
    private void assertValidStatus(String status) {
        if (!ASSIGNABLE_STATUSES.contains(status)) {
            throw new InvalidUserStatusException(status);
        }
    }
}
