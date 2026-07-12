package com.techdesk.ticket.category.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Maps the existing {@code ticket_categories} table (V3 migration).
 * Tenant-scoped: Hibernate schema resolver routes queries to the correct schema.
 */
@Entity
@Table(name = "ticket_categories")
public class TicketCategory {

    @Id
    @Column(nullable = false)
    private UUID id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** Skill tag (matches {@code staff_skills.skill}) the auto-assignment engine requires for this category. */
    @Column(name = "required_skill", length = 50)
    private String requiredSkill;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    /** JPA requires a no-arg constructor. */
    protected TicketCategory() {}

    public TicketCategory(UUID id, String name, String description) {
        this(id, name, description, null);
    }

    public TicketCategory(UUID id, String name, String description, String requiredSkill) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.requiredSkill = requiredSkill;
    }

    public UUID getId()              { return id; }
    public String getName()          { return name; }
    public String getDescription()   { return description; }
    public String getRequiredSkill() { return requiredSkill; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
