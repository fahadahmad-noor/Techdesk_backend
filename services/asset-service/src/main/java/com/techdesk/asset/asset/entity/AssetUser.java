package com.techdesk.asset.asset.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

// Read-only view of the users table for resolving assignee names and roles.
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
