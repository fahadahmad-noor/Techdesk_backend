package com.techdesk.gadget.request.repository;

import com.techdesk.gadget.request.entity.GadgetTypeApprovalRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface GadgetTypeApprovalRuleRepository extends JpaRepository<GadgetTypeApprovalRule, UUID> {

    Optional<GadgetTypeApprovalRule> findByGadgetType(String gadgetType);
}
