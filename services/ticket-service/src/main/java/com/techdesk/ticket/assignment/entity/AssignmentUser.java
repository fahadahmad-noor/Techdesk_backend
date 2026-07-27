package com.techdesk.ticket.assignment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Read-only view of the {@code users} table (V2/V18 migrations) — ticket-service
 * only ever reads user rows for the auto-assignment engine, it never writes them
 * (user-service owns the write path). Same physical tenant schema, so a direct
 * JPA mapping is safe and avoids an inter-service call for every ticket created.
 */
@Entity
@Table(name = "users")
public class AssignmentUser {

    @Id
    private UUID id;

    @Column(nullable = false, length = 30)
    private String role;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "department_id")
    private UUID departmentId;

    @Column(name = "first_name", length = 50)
    private String firstName;

    @Column(name = "last_name", length = 50)
    private String lastName;

    @Column(name = "is_available", nullable = false)
    private boolean available;

    @Column(length = 100)
    private String location;

    protected AssignmentUser() {}

    public UUID getId()          { return id; }
    public String getRole()      { return role; }
    public String getStatus()    { return status; }
    public UUID getDepartmentId(){ return departmentId; }
    public String getFirstName() { return firstName; }
    public String getLastName()  { return lastName; }
    public boolean isAvailable() { return available; }
    public String getLocation()  { return location; }
}
