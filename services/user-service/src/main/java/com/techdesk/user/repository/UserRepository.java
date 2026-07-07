package com.techdesk.user.repository;

import com.techdesk.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    // Filtered list — null params are ignored so all combinations work with one query
    @Query("SELECT u FROM User u WHERE " +
           "(:status IS NULL OR u.status = :status) AND " +
           "(:roleId IS NULL OR u.roleEntity.id = :roleId) AND " +
           "(:departmentId IS NULL OR u.department.id = :departmentId)")
    Page<User> findByFilters(@Param("status") String status,
                             @Param("roleId") UUID roleId,
                             @Param("departmentId") UUID departmentId,
                             Pageable pageable);
}
