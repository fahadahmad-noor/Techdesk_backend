package com.techdesk.report.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/** Read-only mapping of the tenant {@code ticket_categories} table. */
@Entity
@Table(name = "ticket_categories")
public class ReportCategory {

    @Id
    private UUID id;

    @Column(name = "name")
    private String name;

    protected ReportCategory() {}

    public UUID getId()   { return id; }
    public String getName() { return name; }
}
