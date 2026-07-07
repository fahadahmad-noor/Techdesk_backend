package com.techdesk.user.dto.response;

import com.techdesk.user.entity.Department;

import java.util.UUID;

public record DepartmentResponse(UUID id, String name) {
    public static DepartmentResponse from(Department d) {
        return new DepartmentResponse(d.getId(), d.getName());
    }
}
