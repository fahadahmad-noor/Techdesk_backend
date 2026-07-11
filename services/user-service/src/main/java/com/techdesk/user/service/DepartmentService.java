package com.techdesk.user.service;

import com.techdesk.user.dto.request.CreateDepartmentRequest;
import com.techdesk.user.dto.response.DepartmentResponse;
import com.techdesk.user.entity.Department;
import com.techdesk.user.exception.DepartmentNotFoundException;
import com.techdesk.user.repository.DepartmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    public DepartmentService(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    public DepartmentResponse create(CreateDepartmentRequest req) {
        if (departmentRepository.existsByName(req.name())) {
            throw new DepartmentNotFoundException(req.name());
        }
        return DepartmentResponse.from(departmentRepository.save(new Department(req.name())));
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> listAll() {
        return departmentRepository.findAll().stream()
                .map(DepartmentResponse::from)
                .toList();
    }
}
