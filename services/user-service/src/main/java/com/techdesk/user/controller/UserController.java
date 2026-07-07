package com.techdesk.user.controller;

import com.techdesk.common.security.RequiresPermission;
import com.techdesk.user.dto.request.CreateUserRequest;
import com.techdesk.user.dto.request.InviteUserRequest;
import com.techdesk.user.dto.request.UpdateUserRequest;
import com.techdesk.user.dto.response.UserResponse;
import com.techdesk.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    @RequiresPermission("USER_CREATE")
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createUser(req));
    }

    @PostMapping("/invite")
    @RequiresPermission("USER_INVITE")
    public ResponseEntity<UserResponse> inviteUser(@Valid @RequestBody InviteUserRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.inviteUser(req));
    }

    @GetMapping
    @RequiresPermission("USER_VIEW")
    public ResponseEntity<Page<UserResponse>> listUsers(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID roleId,
            @RequestParam(required = false) UUID departmentId,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return ResponseEntity.ok(userService.listUsers(status, roleId, departmentId, pageable));
    }

    @GetMapping("/{id}")
    @RequiresPermission("USER_VIEW")
    public ResponseEntity<UserResponse> getUser(@PathVariable UUID id) {
        return ResponseEntity.ok(userService.getUser(id));
    }

    @PatchMapping("/{id}")
    @RequiresPermission("USER_UPDATE")
    public ResponseEntity<UserResponse> updateUser(@PathVariable UUID id,
                                                    @Valid @RequestBody UpdateUserRequest req) {
        return ResponseEntity.ok(userService.updateUser(id, req));
    }
}
