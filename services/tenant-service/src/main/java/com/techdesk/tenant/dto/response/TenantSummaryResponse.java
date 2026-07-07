package com.techdesk.tenant.dto.response;

import com.techdesk.tenant.entity.TenantPlan;
import com.techdesk.tenant.entity.TenantStatus;

import java.time.LocalDateTime;
import java.util.UUID;

// Returned from GET /api/tenants, GET /api/tenants/{id}, PATCH /api/tenants/{id}/status
// Does NOT include adminEmail — that field only exists at creation time and is not stored on the entity
public class TenantSummaryResponse {

    private UUID id;
    private String companyName;
    private String schemaName;
    private TenantStatus status;
    private TenantPlan plan;
    private LocalDateTime createdAt;

    public TenantSummaryResponse() {}

    public TenantSummaryResponse(UUID id, String companyName, String schemaName,
                                 TenantStatus status, TenantPlan plan, LocalDateTime createdAt) {
        this.id = id;
        this.companyName = companyName;
        this.schemaName = schemaName;
        this.status = status;
        this.plan = plan;
        this.createdAt = createdAt;
    }

    // Getters and Setters

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getSchemaName() { return schemaName; }
    public void setSchemaName(String schemaName) { this.schemaName = schemaName; }

    public TenantStatus getStatus() { return status; }
    public void setStatus(TenantStatus status) { this.status = status; }

    public TenantPlan getPlan() { return plan; }
    public void setPlan(TenantPlan plan) { this.plan = plan; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
