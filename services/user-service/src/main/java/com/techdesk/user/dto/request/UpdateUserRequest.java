package com.techdesk.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record UpdateUserRequest(
        @Size(max = 50) String firstName,
        @Size(max = 50) String lastName,
        UUID roleId,
        UUID departmentId,
        String status
) {}
