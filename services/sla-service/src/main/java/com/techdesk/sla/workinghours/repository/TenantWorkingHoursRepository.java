package com.techdesk.sla.workinghours.repository;

import com.techdesk.sla.workinghours.entity.TenantWorkingHours;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

// Schema-routed by Hibernate multi-tenancy — findAll() returns the current tenant's schedule.
public interface TenantWorkingHoursRepository extends JpaRepository<TenantWorkingHours, UUID> {

    Optional<TenantWorkingHours> findByDayOfWeek(String dayOfWeek);
}
