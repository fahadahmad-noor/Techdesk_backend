package com.techdesk.ticket.category.repository;

import com.techdesk.ticket.category.entity.PriorityRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PriorityRuleRepository extends JpaRepository<PriorityRule, UUID> {

    /** Fetches all active rules for a given category — primary query used by PriorityEngine. */
    List<PriorityRule> findByCategoryIdAndIsActiveTrue(UUID categoryId);

    /** Full list (active + inactive) — used for admin management views. */
    List<PriorityRule> findByCategoryId(UUID categoryId);
}
