package com.techdesk.user.service;

import com.techdesk.user.dto.request.CreateUserRequest;
import com.techdesk.user.dto.request.InviteUserRequest;
import com.techdesk.user.dto.request.UpdateUserRequest;
import com.techdesk.user.dto.response.UserResponse;
import com.techdesk.user.entity.User;
import com.techdesk.user.exception.DepartmentNotFoundException;
import com.techdesk.user.exception.RoleNotFoundException;
import com.techdesk.user.exception.UserAlreadyExistsException;
import com.techdesk.user.exception.UserNotFoundException;
import com.techdesk.user.repository.DepartmentRepository;
import com.techdesk.user.repository.RoleRepository;
import com.techdesk.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public UserService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       DepartmentRepository departmentRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.departmentRepository = departmentRepository;
    }

    public UserResponse createUser(CreateUserRequest req) {
        if (userRepository.existsByEmail(req.email())) {
            throw new UserAlreadyExistsException(req.email());
        }

        var role = roleRepository.findById(req.roleId())
                .orElseThrow(() -> new RoleNotFoundException(req.roleId()));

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

        var dept = req.departmentId() != null
                ? departmentRepository.findById(req.departmentId())
                        .orElseThrow(() -> new DepartmentNotFoundException(req.departmentId()))
                : null;

        // INVITED status — no password yet, auth-service handles set-password via invite token
        var user = new User(
                UUID.randomUUID(),
                req.email(),
                "",  // empty — must be set via reset-password flow
                "",
                "",
                "INVITED",
                role,
                dept
        );

        var saved = userRepository.save(user);
        log.info("Invited user id={} email={}", saved.getId(), saved.getEmail());
        return UserResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(UUID id) {
        return UserResponse.from(userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id)));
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
        if (req.status() != null)    user.setStatus(req.status());

        if (req.roleId() != null) {
            var role = roleRepository.findById(req.roleId())
                    .orElseThrow(() -> new RoleNotFoundException(req.roleId()));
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
}
