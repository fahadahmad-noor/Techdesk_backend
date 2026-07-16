package com.techdesk.asset.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Maps {@code public.audit_logs} — always the public schema, never a tenant schema.
 * Mirrors auth-service's proven entity shape. The JSONB {@code old_value}/{@code new_value}
 * columns exist in the table (V2) but are intentionally not mapped here yet; rich state-diff
 * capture arrives in Phase 5.2 (gadget audit replay) where it is actually required, and the
 * HMAC {@code signature} column is populated in Phase 6.3.
 */
@Entity
@Table(name = "audit_logs", schema = "public")
public class AuditLog {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", length = 50)
    private String tenantId;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(name = "actor_email", length = 100)
    private String actorEmail;

    @Column(nullable = false, length = 100)
    private String action;

    @Column(name = "entity_type", length = 50)
    private String entityType;

    @Column(name = "entity_id")
    private UUID entityId;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", columnDefinition = "TEXT")
    private String userAgent;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    protected AuditLog() {}

    public AuditLog(UUID id, String tenantId, UUID actorId, String actorEmail,
                    String action, String entityType, UUID entityId,
                    String ipAddress, String userAgent, LocalDateTime timestamp) {
        this.id = id;
        this.tenantId = tenantId;
        this.actorId = actorId;
        this.actorEmail = actorEmail;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent;
        this.timestamp = timestamp;
    }

    public UUID getId()            { return id; }
    public String getTenantId()    { return tenantId; }
    public UUID getActorId()       { return actorId; }
    public String getActorEmail()  { return actorEmail; }
    public String getAction()      { return action; }
    public String getEntityType()  { return entityType; }
    public UUID getEntityId()      { return entityId; }
    public String getIpAddress()   { return ipAddress; }
    public String getUserAgent()   { return userAgent; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
