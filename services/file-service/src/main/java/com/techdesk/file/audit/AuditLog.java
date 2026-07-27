package com.techdesk.file.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// Maps public.audit_logs for recording file upload/download audit entries.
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

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "old_value")
    private String oldValue;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_value")
    private String newValue;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", columnDefinition = "TEXT")
    private String userAgent;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    protected AuditLog() {}

    public AuditLog(UUID id, String tenantId, UUID actorId, String actorEmail,
                    String action, String entityType, UUID entityId,
                    String oldValue, String newValue,
                    String ipAddress, String userAgent, LocalDateTime timestamp) {
        this.id         = id;
        this.tenantId   = tenantId;
        this.actorId    = actorId;
        this.actorEmail = actorEmail;
        this.action     = action;
        this.entityType = entityType;
        this.entityId   = entityId;
        this.oldValue   = oldValue;
        this.newValue   = newValue;
        this.ipAddress  = ipAddress;
        this.userAgent  = userAgent;
        this.timestamp  = timestamp;
    }

    public UUID getId()                { return id; }
    public String getTenantId()        { return tenantId; }
    public UUID getActorId()           { return actorId; }
    public String getActorEmail()      { return actorEmail; }
    public String getAction()          { return action; }
    public String getEntityType()      { return entityType; }
    public UUID getEntityId()          { return entityId; }
    public String getOldValue()        { return oldValue; }
    public String getNewValue()        { return newValue; }
    public String getIpAddress()       { return ipAddress; }
    public String getUserAgent()       { return userAgent; }
    public LocalDateTime getTimestamp(){ return timestamp; }
}
