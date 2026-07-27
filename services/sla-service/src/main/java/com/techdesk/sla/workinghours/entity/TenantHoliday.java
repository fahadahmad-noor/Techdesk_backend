package com.techdesk.sla.workinghours.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Maps {@code tenant_holidays} (V29). A configured holiday date is treated as a non-working
 * day by {@link com.techdesk.sla.workinghours.service.BusinessHoursCalculator}, pausing the
 * SLA timer on that date.
 */
@Entity
@Table(name = "tenant_holidays")
public class TenantHoliday {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "holiday_date", nullable = false, unique = true)
    private LocalDate holidayDate;

    @Column(length = 100)
    private String label;

    protected TenantHoliday() {}

    public TenantHoliday(UUID id, LocalDate holidayDate, String label) {
        this.id = id;
        this.holidayDate = holidayDate;
        this.label = label;
    }

    public UUID getId()             { return id; }
    public LocalDate getHolidayDate() { return holidayDate; }
    public String getLabel()        { return label; }
}
