package com.techdesk.notification.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Read-only view of the tenant's users table — used solely to resolve role-broadcast
 * notification events ("notify every IT_MANAGER") to concrete recipients. Same
 * physical schema, so a direct mapping avoids a user-service call per event.
 */
@Entity
@Table(name = "users")
public class NotificationUser {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(nullable = false, length = 30)
    private String role;

    @Column(nullable = false, length = 20)
    private String status;

    protected NotificationUser() {}

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getRole() { return role; }
    public String getStatus() { return status; }
}
