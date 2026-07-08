package com.techdesk.ticket.category.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Represents a configurable priority rule per tenant category.
 * Keywords are stored comma-separated (split in service layer) to avoid
 * extra Hibernate mapping libraries and maintain H2 test compatibility.
 */
@Entity
@Table(name = "priority_rules")
public class PriorityRule {

    @Id
    @Column(nullable = false)
    private UUID id;

    /**
     * The category this rule applies to. Lazy-loaded — we only need the ID
     * in most engine evaluations.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private TicketCategory category;

    /**
     * Comma-separated keyword list. Empty or blank = wildcard (matches any description).
     * Example: "breach,hack,ransomware"
     */
    @Column(length = 1000)
    private String keywords;

    /**
     * Department name to match against ticket reporter's department.
     * NULL means wildcard — rule fires for any department.
     */
    @Column(name = "reporter_dept", length = 100)
    private String reporterDept;

    /** The priority this rule votes for when it fires. */
    @Column(name = "result_priority", nullable = false, length = 20)
    private String resultPriority;

    /** Contribution weight added to the result_priority bucket when rule matches. */
    @Column(nullable = false)
    private int weight = 10;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    /** JPA requires a no-arg constructor. */
    protected PriorityRule() {}

    public PriorityRule(UUID id, TicketCategory category, String keywords,
                        String reporterDept, String resultPriority, int weight) {
        this.id = id;
        this.category = category;
        this.keywords = keywords;
        this.reporterDept = reporterDept;
        this.resultPriority = resultPriority;
        this.weight = weight;
    }

    public UUID getId()              { return id; }
    public TicketCategory getCategory() { return category; }
    public String getKeywords()      { return keywords; }
    public String getReporterDept()  { return reporterDept; }
    public String getResultPriority(){ return resultPriority; }
    public int getWeight()           { return weight; }
    public boolean isActive()        { return isActive; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setIsActive(boolean active) { this.isActive = active; }
}
