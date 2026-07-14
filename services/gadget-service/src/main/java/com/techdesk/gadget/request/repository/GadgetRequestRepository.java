package com.techdesk.gadget.request.repository;

import com.techdesk.gadget.request.entity.GadgetRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GadgetRequestRepository extends JpaRepository<GadgetRequest, UUID> {

    Page<GadgetRequest> findByEmployeeId(UUID employeeId, Pageable pageable);

    Page<GadgetRequest> findByStatus(String status, Pageable pageable);
}
