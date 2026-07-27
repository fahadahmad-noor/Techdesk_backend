package com.techdesk.sla.policy.repository;

import com.techdesk.sla.policy.entity.SlaPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Schema-routed by Hibernate multi-tenancy, so every query is automatically tenant-scoped.
public interface SlaPolicyRepository extends JpaRepository<SlaPolicy, UUID> {

    Optional<SlaPolicy> findByCategoryIdAndPriority(UUID categoryId, String priority);

    List<SlaPolicy> findAllByCategoryId(UUID categoryId);
}
