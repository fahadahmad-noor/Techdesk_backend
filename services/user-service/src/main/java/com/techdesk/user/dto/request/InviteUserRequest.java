package com.techdesk.user.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record InviteUserRequest(
        @NotBlank @Email String email,
        @NotNull UUID roleId,
        UUID departmentId
) {}
