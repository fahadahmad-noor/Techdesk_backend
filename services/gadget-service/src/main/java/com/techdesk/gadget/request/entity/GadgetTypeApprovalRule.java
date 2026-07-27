package com.techdesk.gadget.request.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

// Configuration entity for gadget approval rules.
@Entity
@Table(name = "gadget_type_approval_rules")
public class GadgetTypeApprovalRule {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "gadget_type", nullable = false, unique = true, length = 50)
    private String gadgetType;

    @Column(name = "requires_manager_approval", nullable = false)
    private boolean requiresManagerApproval;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    // JPA requires a no-arg constructor.
    protected GadgetTypeApprovalRule() {}

    public GadgetTypeApprovalRule(UUID id, String gadgetType, boolean requiresManagerApproval) {
        this.id = id;
        this.gadgetType = gadgetType;
        this.requiresManagerApproval = requiresManagerApproval;
        this.createdAt = LocalDateTime.now();
    }

    public UUID getId()                      { return id; }
    public String getGadgetType()            { return gadgetType; }
    public boolean isRequiresManagerApproval(){ return requiresManagerApproval; }
    public LocalDateTime getCreatedAt()      { return createdAt; }
}
