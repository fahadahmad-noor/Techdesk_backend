package com.techdesk.ticket.assignment.repository;

import com.techdesk.ticket.assignment.entity.StaffSkill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StaffSkillRepository extends JpaRepository<StaffSkill, StaffSkill.Id> {

    List<StaffSkill> findByIdStaffIdIn(Collection<UUID> staffIds);
}
