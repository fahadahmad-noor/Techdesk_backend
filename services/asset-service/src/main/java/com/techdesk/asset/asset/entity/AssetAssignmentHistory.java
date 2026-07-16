package com.techdesk.asset.asset.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Maps the existing {@code asset_assignment_history} table (V7 migration). One row is opened
 * on each assignment ({@code returnedAt} null) and closed on return.
 */
@Entity
@Table(name = "asset_assignment_history")
public class AssetAssignmentHistory {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "asset_id")
    private UUID assetId;

    @Column(name = "employee_id")
    private UUID employeeId;

    @Column(name = "assigned_by")
    private UUID assignedBy;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(name = "returned_at")
    private LocalDateTime returnedAt;

    protected AssetAssignmentHistory() {}

    /** Opens a new (currently-active) assignment record. */
    public static AssetAssignmentHistory open(UUID assetId, UUID employeeId, UUID assignedBy) {
        AssetAssignmentHistory h = new AssetAssignmentHistory();
        h.id         = UUID.randomUUID();
        h.assetId    = assetId;
        h.employeeId = employeeId;
        h.assignedBy = assignedBy;
        h.assignedAt = LocalDateTime.now();
        return h;
    }

    /** Marks this assignment as ended. */
    public void close() {
        this.returnedAt = LocalDateTime.now();
    }

    public UUID getId()             { return id; }
    public UUID getAssetId()        { return assetId; }
    public UUID getEmployeeId()     { return employeeId; }
    public UUID getAssignedBy()     { return assignedBy; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public LocalDateTime getReturnedAt() { return returnedAt; }
}
