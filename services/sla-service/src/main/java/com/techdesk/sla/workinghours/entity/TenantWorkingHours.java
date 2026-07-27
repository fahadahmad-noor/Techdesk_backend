package com.techdesk.sla.workinghours.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalTime;
import java.util.UUID;

/**
 * Maps {@code tenant_working_hours} (V25 migration). One row per day of week describing
 * the tenant's working window. Powers the business-hours-aware SLA timer.
 */
@Entity
@Table(name = "tenant_working_hours")
public class TenantWorkingHours {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "day_of_week", nullable = false, length = 3)
    private String dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "is_working_day", nullable = false)
    private boolean isWorkingDay = true;

    protected TenantWorkingHours() {}

    public TenantWorkingHours(UUID id, String dayOfWeek, LocalTime startTime,
                              LocalTime endTime, boolean isWorkingDay) {
        this.id = id;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.isWorkingDay = isWorkingDay;
    }

    public void update(LocalTime startTime, LocalTime endTime, boolean isWorkingDay) {
        this.startTime = startTime;
        this.endTime = endTime;
        this.isWorkingDay = isWorkingDay;
    }

    public UUID getId()            { return id; }
    public String getDayOfWeek()   { return dayOfWeek; }
    public LocalTime getStartTime(){ return startTime; }
    public LocalTime getEndTime()  { return endTime; }
    public boolean isWorkingDay()  { return isWorkingDay; }
}
