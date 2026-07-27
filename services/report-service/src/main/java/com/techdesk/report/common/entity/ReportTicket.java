package com.techdesk.report.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/** Read-only mapping of the tenant {@code tickets} table for reporting aggregations. */
@Entity
@Table(name = "tickets")
public class ReportTicket {

    @Id
    private UUID id;

    @Column(name = "status")
    private String status;

    @Column(name = "priority")
    private String priority;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "assigned_to")
    private UUID assignedTo;

    @Column(name = "is_sla_breached")
    private boolean slaBreached;

    @Column(name = "sla_due_at")
    private LocalDateTime slaDueAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "first_response_at")
    private LocalDateTime firstResponseAt;

    protected ReportTicket() {}

    public UUID getId()                { return id; }
    public String getStatus()          { return status; }
    public String getPriority()        { return priority; }
    public UUID getCategoryId()        { return categoryId; }
    public UUID getAssignedTo()        { return assignedTo; }
    public boolean isSlaBreached()     { return slaBreached; }
    public LocalDateTime getSlaDueAt() { return slaDueAt; }
    public LocalDateTime getCreatedAt(){ return createdAt; }
    public LocalDateTime getResolvedAt(){ return resolvedAt; }
    public LocalDateTime getFirstResponseAt(){ return firstResponseAt; }
}
