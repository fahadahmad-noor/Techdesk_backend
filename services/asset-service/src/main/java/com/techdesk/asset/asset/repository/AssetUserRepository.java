package com.techdesk.asset.asset.repository;

import com.techdesk.asset.asset.entity.AssetUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Read-only access to the tenant's {@code users} table. */
public interface AssetUserRepository extends JpaRepository<AssetUser, UUID> {

    /** Recipients for role-targeted notifications (e.g. IT Managers for warranty alerts). */
    List<AssetUser> findByRoleAndStatus(String role, String status);
}
