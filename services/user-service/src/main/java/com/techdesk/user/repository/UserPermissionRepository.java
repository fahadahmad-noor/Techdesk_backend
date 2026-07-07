package com.techdesk.user.repository;

import com.techdesk.user.entity.UserPermission;
import com.techdesk.user.entity.UserPermissionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface UserPermissionRepository extends JpaRepository<UserPermission, UserPermissionId> {

    // Fetch all per-user overrides for a given user
    @Query("SELECT up FROM UserPermission up JOIN FETCH up.permission WHERE up.user.id = :userId")
    List<UserPermission> findByUserId(@Param("userId") UUID userId);
}
