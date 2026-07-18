package com.techdesk.audit.auditlog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Read-only view of public.audit_logs. audit-service never writes through JPA (the shared
 * AuditLogWriter owns inserts) and never mutates rows (a DB trigger blocks UPDATE/DELETE), so this
 * entity exposes getters only. old_value/new_value are read as raw JSON text.
 */
@Entity
@Table(name = "audit_logs", schema = "public")
public class AuditLog {

    @Id
    private UUID id;

    @Column(name = "tenant_id")
    private String tenantId;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(name = "actor_email")
    private String actorEmail;

    @Column(name = "action")
    private String action;

    @Column(name = "entity_type")
    private String entityType;

    @Column(name = "entity_id")
    private UUID entityId;

    @Column(name = "old_value")
    private String oldValue;

    @Column(name = "new_value")
    private String newValue;

    @Column(name = "signature")
    private String signature;

    @Column(name = "ip_address")
    private String ipAddress;

    @Column(name = "user_agent")
    private String userAgent;

    @Column(name = "timestamp")
    private LocalDateTime timestamp;

    protected AuditLog() {}

    public UUID getId()            { return id; }
    public String getTenantId()    { return tenantId; }
    public UUID getActorId()       { return actorId; }
    public String getActorEmail()  { return actorEmail; }
    public String getAction()      { return action; }
    public String getEntityType()  { return entityType; }
    public UUID getEntityId()      { return entityId; }
    public String getOldValue()    { return oldValue; }
    public String getNewValue()    { return newValue; }
    public String getSignature()   { return signature; }
    public String getIpAddress()   { return ipAddress; }
    public String getUserAgent()   { return userAgent; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
