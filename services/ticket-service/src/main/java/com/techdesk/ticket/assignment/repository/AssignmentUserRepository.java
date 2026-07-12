package com.techdesk.ticket.assignment.repository;

import com.techdesk.ticket.assignment.entity.AssignmentUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AssignmentUserRepository extends JpaRepository<AssignmentUser, UUID> {

    /** Candidate pool for auto-assignment: active IT staff. */
    List<AssignmentUser> findByRoleAndStatus(String role, String status);
}
