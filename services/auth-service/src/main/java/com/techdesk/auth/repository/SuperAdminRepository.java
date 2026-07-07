package com.techdesk.auth.repository;

import com.techdesk.auth.entity.SuperAdmin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

// Read-only DAO for public.super_admins — used by CustomUserDetailsService before tenant user lookup
public interface SuperAdminRepository extends JpaRepository<SuperAdmin, UUID> {

    Optional<SuperAdmin> findByEmail(String email);

    boolean existsByEmail(String email);
}
