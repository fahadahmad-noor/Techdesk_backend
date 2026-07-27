package com.techdesk.sla.scheduler;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Narrow SLA-focused mapping of the tenant {@code tickets} table. sla-service owns only the
 * SLA columns of a ticket; it never manages the full ticket lifecycle. Flag updates go through
 * {@code @Modifying} queries in {@link TicketSlaRepository}, so no {@code @Version} field is
 * mapped here and the SLA scan never contends with ticket-service on optimistic locking.
 */
@Entity
@Table(name = "tickets")
public class TicketSlaView {

    @Id
    private UUID id;

    @Column(name = "title")
    private String title;

    @Column(name = "status")
    private String status;

    @Column(name = "assigned_to")
    private UUID assignedTo;

    @Column(name = "sla_due_at")
    private LocalDateTime slaDueAt;

    @Column(name = "is_sla_breached")
    private boolean slaBreached;

    @Column(name = "sla_warning_sent")
    private boolean slaWarningSent;

    protected TicketSlaView() {}

    public UUID getId()               { return id; }
    public String getTitle()          { return title; }
    public String getStatus()         { return status; }
    public UUID getAssignedTo()       { return assignedTo; }
    public LocalDateTime getSlaDueAt(){ return slaDueAt; }
    public boolean isSlaBreached()    { return slaBreached; }
    public boolean isSlaWarningSent() { return slaWarningSent; }
}
