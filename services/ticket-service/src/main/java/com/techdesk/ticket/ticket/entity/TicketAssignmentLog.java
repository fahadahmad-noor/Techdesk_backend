package com.techdesk.ticket.ticket.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Maps the {@code ticket_assignment_logs} table created by V17 migration. */
@Entity
@Table(name = "ticket_assignment_logs")
public class TicketAssignmentLog {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    /** The user (usually IT staff) that the ticket is assigned/was assigned to. May be null for status-only changes. */
    @Column(name = "assigned_to")
    private UUID assignedTo;

    /** The actor who triggered this action (system, manager, staff member). */
    @Column(name = "assigned_by")
    private UUID assignedBy;

    /** Event type */
    @Column(nullable = false, length = 50)
    private String action;

    /** JSON string describing the reason for this action. Stored as TEXT for H2 compatibility. */
    @Column(name = "reason_json", columnDefinition = "TEXT")
    private String reasonJson;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /** JPA requires a no-arg constructor. */
    protected TicketAssignmentLog() {}

    public TicketAssignmentLog(UUID id, Ticket ticket, UUID assignedTo,
                               UUID assignedBy, String action, String reasonJson) {
        this.id         = id;
        this.ticket     = ticket;
        this.assignedTo = assignedTo;
        this.assignedBy = assignedBy;
        this.action     = action;
        this.reasonJson = reasonJson;
        this.createdAt  = LocalDateTime.now();
    }

    public UUID getId()              { return id; }
    public Ticket getTicket()        { return ticket; }
    public UUID getAssignedTo()      { return assignedTo; }
    public UUID getAssignedBy()      { return assignedBy; }
    public String getAction()        { return action; }
    public String getReasonJson()    { return reasonJson; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
