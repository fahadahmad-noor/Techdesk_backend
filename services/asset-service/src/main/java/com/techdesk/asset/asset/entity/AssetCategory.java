package com.techdesk.asset.asset.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

// A tenant-defined asset category (e.g. LAPTOP, MONITOR). Replaces the previous
// hardcoded 8-value list so each tenant can manage its own categories.
@Entity
@Table(name = "asset_categories")
public class AssetCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    protected AssetCategory() {}

    public AssetCategory(String name) {
        this.name      = name;
        this.active    = true;
        this.createdAt = LocalDateTime.now();
    }

    public void rename(String newName) {
        this.name = newName;
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public UUID getId()              { return id; }
    public String getName()          { return name; }
    public boolean isActive()        { return active; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
