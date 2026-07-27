package com.techdesk.report.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/** Read-only mapping of the tenant {@code assets} table for utilization reporting. */
@Entity
@Table(name = "assets")
public class ReportAsset {

    @Id
    private UUID id;

    @Column(name = "status")
    private String status;

    @Column(name = "category")
    private String category;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    protected ReportAsset() {}

    public UUID getId()      { return id; }
    public String getStatus() { return status; }
    public String getCategory() { return category; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
}
