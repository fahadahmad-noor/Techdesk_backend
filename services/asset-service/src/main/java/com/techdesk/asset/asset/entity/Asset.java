package com.techdesk.asset.asset.entity;

import com.techdesk.asset.asset.exception.InvalidAssetStateException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Maps the existing {@code assets} table (V6 migration + V20 soft-delete column). */
@Entity
@Table(name = "assets")
public class Asset {

    public static final String STATUS_AVAILABLE = "AVAILABLE";
    public static final String STATUS_ASSIGNED  = "ASSIGNED";

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "asset_tag", nullable = false, length = 50)
    private String assetTag;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 50)
    private String category;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "assigned_to")
    private UUID assignedTo;

    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    @Column(name = "warranty_expiry")
    private LocalDate warrantyExpiry;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    protected Asset() {}

    /** Creates a new AVAILABLE asset. */
    public Asset(UUID id, String assetTag, String name, String category,
                 LocalDate purchaseDate, LocalDate warrantyExpiry) {
        this.id             = id;
        this.assetTag       = assetTag;
        this.name           = name;
        this.category       = category;
        this.status         = STATUS_AVAILABLE;
        this.purchaseDate   = purchaseDate;
        this.warrantyExpiry = warrantyExpiry;
        this.createdAt      = LocalDateTime.now();
    }


    // Domain behaviour — state guards live on the entity


    public boolean isAssigned() {
        return STATUS_ASSIGNED.equals(status);
    }

    /** Assigns to an employee. Only valid from AVAILABLE. */
    public void assignTo(UUID employeeId) {
        if (!STATUS_AVAILABLE.equals(status)) {
            throw new InvalidAssetStateException(
                    "Asset " + assetTag + " cannot be assigned from status " + status);
        }
        this.status     = STATUS_ASSIGNED;
        this.assignedTo = employeeId;
    }

    /** Returns the asset to stock. Only valid from ASSIGNED. */
    public void markReturned() {
        if (!STATUS_ASSIGNED.equals(status)) {
            throw new InvalidAssetStateException(
                    "Asset " + assetTag + " cannot be returned from status " + status);
        }
        this.status     = STATUS_AVAILABLE;
        this.assignedTo = null;
    }

    /** Updates lifecycle status directly (e.g. UNDER_REPAIR, LOST) — used by admin edits. */
    public void changeStatus(String newStatus) {
        this.status = newStatus;
    }

    public void updateDetails(String name, String category,
                              LocalDate purchaseDate, LocalDate warrantyExpiry) {
        if (name != null)           this.name = name;
        if (category != null)       this.category = category;
        if (purchaseDate != null)   this.purchaseDate = purchaseDate;
        if (warrantyExpiry != null) this.warrantyExpiry = warrantyExpiry;
    }

    public void softDelete() {
        this.deletedAt = LocalDateTime.now();
    }


    // Accessors


    public UUID getId()               { return id; }
    public String getAssetTag()       { return assetTag; }
    public String getName()           { return name; }
    public String getCategory()       { return category; }
    public String getStatus()         { return status; }
    public UUID getAssignedTo()       { return assignedTo; }
    public LocalDate getPurchaseDate(){ return purchaseDate; }
    public LocalDate getWarrantyExpiry() { return warrantyExpiry; }
    public LocalDateTime getCreatedAt()  { return createdAt; }
    public LocalDateTime getDeletedAt()  { return deletedAt; }
}
