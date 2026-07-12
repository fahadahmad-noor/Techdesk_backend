package com.techdesk.asset.asset.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Read-only view of the {@code users} table (V2 migration). asset-service only reads users —
 * to resolve an assignee's name for the double-assignment error message and to find IT
 * Managers for warranty alerts — it never writes them (user-service owns the write path).
 * Same physical tenant schema, so a direct JPA mapping is safe and avoids an inter-service
 * call on every assign operation.
 */
@Entity
@Table(name = "users")
public class AssetUser {

    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 50)
    private String lastName;

    @Column(nullable = false, length = 30)
    private String role;

    @Column(nullable = false, length = 20)
    private String status;

    protected AssetUser() {}

    public UUID getId()        { return id; }
    public String getEmail()   { return email; }
    public String getFirstName() { return firstName; }
    public String getLastName()  { return lastName; }
    public String getRole()    { return role; }
    public String getStatus()  { return status; }

    public String getFullName() {
        return firstName + " " + lastName;
    }
}
