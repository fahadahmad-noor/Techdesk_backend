package com.techdesk.sla.policy.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Maps the existing {@code sla_policies} table (V10 migration). Stores only the
 * category UUID (no @ManyToOne) because ticket_categories lives in the ticket-service
 * domain — the SLA service treats the category as an opaque identifier.
 */
@Entity
@Table(name = "sla_policies")
public class SlaPolicy {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(nullable = false, length = 20)
    private String priority;

    @Column(name = "response_time_hours", nullable = false)
    private int responseTimeHours;

    @Column(name = "resolution_time_hours", nullable = false)
    private int resolutionTimeHours;

    protected SlaPolicy() {}

    public SlaPolicy(UUID id, UUID categoryId, String priority,
                     int responseTimeHours, int resolutionTimeHours) {
        this.id = id;
        this.categoryId = categoryId;
        this.priority = priority;
        this.responseTimeHours = responseTimeHours;
        this.resolutionTimeHours = resolutionTimeHours;
    }

    // Mutators for the upsert path (updating an existing policy in place).
    public void updateTimes(int responseTimeHours, int resolutionTimeHours) {
        this.responseTimeHours = responseTimeHours;
        this.resolutionTimeHours = resolutionTimeHours;
    }

    public UUID getId()              { return id; }
    public UUID getCategoryId()      { return categoryId; }
    public String getPriority()      { return priority; }
    public int getResponseTimeHours()   { return responseTimeHours; }
    public int getResolutionTimeHours() { return resolutionTimeHours; }
}
