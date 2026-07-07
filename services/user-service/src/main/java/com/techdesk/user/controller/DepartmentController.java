package com.techdesk.user.controller;

import com.techdesk.common.security.RequiresPermission;
import com.techdesk.user.dto.request.CreateDepartmentRequest;
import com.techdesk.user.dto.response.DepartmentResponse;
import com.techdesk.user.service.DepartmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/departments")
public class DepartmentController {

    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @PostMapping
    @RequiresPermission("DEPARTMENT_MANAGE")
    public ResponseEntity<DepartmentResponse> create(@Valid @RequestBody CreateDepartmentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(departmentService.create(req));
    }

    @GetMapping
    public ResponseEntity<List<DepartmentResponse>> listAll() {
        return ResponseEntity.ok(departmentService.listAll());
    }
}
