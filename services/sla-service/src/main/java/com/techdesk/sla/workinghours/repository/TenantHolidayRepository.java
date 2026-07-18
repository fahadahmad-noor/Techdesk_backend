package com.techdesk.sla.workinghours.repository;

import com.techdesk.sla.workinghours.entity.TenantHoliday;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

// Schema-routed — every query is scoped to the current tenant.
public interface TenantHolidayRepository extends JpaRepository<TenantHoliday, UUID> {

    Optional<TenantHoliday> findByHolidayDate(LocalDate holidayDate);
}
