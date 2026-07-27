package com.techdesk.gadget.request.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

// Entity representing an employee's gadget request and its workflow.
@Entity
@Table(name = "gadget_requests")
public class GadgetRequest {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @Column(name = "gadget_type", nullable = false, length = 50)
    private String gadgetType;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "asset_id")
    private UUID assetId;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // JPA requires a no-arg constructor.
    protected GadgetRequest() {}

    // Factory constructor for new requests.
    public GadgetRequest(UUID id, UUID employeeId, String gadgetType, String reason) {
        this.id = id;
        this.employeeId = employeeId;
        this.gadgetType = gadgetType;
        this.status = "REQUESTED";
        this.reason = reason;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    // --- Domain mutation methods (each validates via StatusMachine) ---

    // Transitions to a new status after validating the move is legal.
    public String moveTo(String newStatus) {
        String oldStatus = this.status;
        com.techdesk.gadget.request.service.GadgetRequestStatusMachine.validate(oldStatus, newStatus);
        this.status = newStatus;
        this.updatedAt = LocalDateTime.now();
        return oldStatus;
    }

    // Marks as approved by manager.
    public String approve(UUID actorId) {
        String oldStatus = moveTo("APPROVED");
        this.approvedBy = actorId;
        return oldStatus;
    }

    // Marks as rejected with manager's reason.
    public String reject(UUID actorId, String rejectionReason) {
        String oldStatus = moveTo("REJECTED");
        this.approvedBy = actorId;
        this.rejectionReason = rejectionReason;
        return oldStatus;
    }

    // Links reserved asset.
    public void reserveAsset(UUID assetId) {
        this.assetId = assetId;
        this.updatedAt = LocalDateTime.now();
    }

    // Confirms final handover to employee.
    public String assignToEmployee() {
        return moveTo("ASSIGNED");
    }

    // Cancels from any non-terminal state.
    public String cancel() {
        return moveTo("CANCELLED");
    }

    // --- Accessors (no setters — mutations only through domain methods) ---

    public UUID getId()                 { return id; }
    public UUID getEmployeeId()         { return employeeId; }
    public String getGadgetType()       { return gadgetType; }
    public String getStatus()           { return status; }
    public String getReason()           { return reason; }
    public UUID getApprovedBy()         { return approvedBy; }
    public String getRejectionReason()  { return rejectionReason; }
    public UUID getAssetId()            { return assetId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
