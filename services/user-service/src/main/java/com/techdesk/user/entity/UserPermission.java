package com.techdesk.user.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "user_permissions")
public class UserPermission {

    @EmbeddedId
    private UserPermissionId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("permissionId")
    @JoinColumn(name = "permission_id")
    private Permission permission;

    // true = grant, false = explicit deny (overrides role-level grant)
    @Column(name = "is_granted", nullable = false)
    private boolean isGranted;

    @Column(name = "granted_by")
    private UUID grantedBy;

    @Column(name = "granted_at")
    private LocalDateTime grantedAt = LocalDateTime.now();

    // JPA required
    protected UserPermission() {}

    public UserPermission(User user, Permission permission, boolean isGranted, UUID grantedBy) {
        this.id = new UserPermissionId(user.getId(), permission.getId());
        this.user = user;
        this.permission = permission;
        this.isGranted = isGranted;
        this.grantedBy = grantedBy;
    }

    public boolean isGranted() { return isGranted; }
    public Permission getPermission() { return permission; }
}
