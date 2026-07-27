package com.techdesk.asset.asset.repository;

import com.techdesk.asset.asset.entity.AssetUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

// Read-only access to the tenant's users table.
public interface AssetUserRepository extends JpaRepository<AssetUser, UUID> {

    // Recipients for role-targeted notifications.
    List<AssetUser> findByRoleAndStatus(String role, String status);

    // Active users, name-ordered — backs the assign-asset employee picker.
    List<AssetUser> findByStatusOrderByFirstNameAscLastNameAsc(String status);
}
