package com.techdesk.ticket.ticket.entity;

import com.techdesk.ticket.category.entity.TicketCategory;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Maps the existing {@code tickets} table (V4 migration). */
@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    /** Lifecycle state machine transitions are enforced by {@link com.techdesk.ticket.ticket.service.TicketStatusMachine}. */
    @Column(nullable = false, length = 30)
    private String status;

    /** Determined by the {@link com.techdesk.ticket.category.service.PriorityEngine} at creation time. */
    @Column(nullable = false, length = 20)
    private String priority;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private TicketCategory category;

    /** UUID of the user who created the ticket */
    @Column(name = "reporter_id")
    private UUID reporterId;

    /** UUID of the IT staff member currently responsible for this ticket. */
    @Column(name = "assigned_to")
    private UUID assignedTo;

    @Column(name = "sla_due_at")
    private LocalDateTime slaDueAt;

    @Column(name = "is_sla_breached", nullable = false)
    private boolean isSlaBreached = false;

    /** Hibernate optimistic-lock counter. */
    @Version
    @Column(nullable = false)
    private int version;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /** JPA requires a no-arg constructor. */
    protected Ticket() {}

    /**
     * Full constructor used by {@link com.techdesk.ticket.ticket.service.TicketService}
     * when creating a new ticket.
     */
    public Ticket(UUID id, String title, String description,
                  String status, String priority,
                  TicketCategory category, UUID reporterId) {
        this.id          = id;
        this.title       = title;
        this.description = description;
        this.status      = status;
        this.priority    = priority;
        this.category    = category;
        this.reporterId  = reporterId;
        this.createdAt   = LocalDateTime.now();
        this.updatedAt   = LocalDateTime.now();
    }


    // Mutators (package-private to force use through TicketService)


    public void updateStatus(String newStatus) {
        this.status    = newStatus;
        this.updatedAt = LocalDateTime.now();
    }

    public void assignTo(UUID staffId) {
        this.assignedTo = staffId;
        this.updatedAt  = LocalDateTime.now();
    }


    // Accessors


    public UUID getId()                { return id; }
    public String getTitle()           { return title; }
    public String getDescription()     { return description; }
    public String getStatus()          { return status; }
    public String getPriority()        { return priority; }
    public TicketCategory getCategory(){ return category; }
    public UUID getReporterId()        { return reporterId; }
    public UUID getAssignedTo()        { return assignedTo; }
    public LocalDateTime getSlaDueAt() { return slaDueAt; }
    public boolean isSlaBreached()     { return isSlaBreached; }
    public int getVersion()            { return version; }
    public LocalDateTime getCreatedAt(){ return createdAt; }
    public LocalDateTime getUpdatedAt(){ return updatedAt; }
}
