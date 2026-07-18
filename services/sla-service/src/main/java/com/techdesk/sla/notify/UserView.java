package com.techdesk.sla.notify;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Read-only view of the tenant {@code users} table, used only to resolve notification
 * recipients (assigned staff email, IT managers). Never mutated by sla-service.
 */
@Entity
@Table(name = "users")
public class UserView {

    @Id
    private UUID id;

    @Column(name = "email")
    private String email;

    @Column(name = "role")
    private String role;

    protected UserView() {}

    public UUID getId()     { return id; }
    public String getEmail(){ return email; }
    public String getRole() { return role; }
}
