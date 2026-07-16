package com.techdesk.user.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Maps the {@code invite_tokens} table (V19 migration) — one-time invite-acceptance tokens. */
@Entity
@Table(name = "invite_tokens")
public class InviteToken {

    @Id
    @Column(nullable = false)
    private UUID token;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private boolean used;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    protected InviteToken() {}

    public InviteToken(UUID token, UUID userId, LocalDateTime expiresAt) {
        this.token = token;
        this.userId = userId;
        this.expiresAt = expiresAt;
        this.used = false;
    }

    public UUID getToken()             { return token; }
    public UUID getUserId()            { return userId; }
    public LocalDateTime getExpiresAt(){ return expiresAt; }
    public boolean isUsed()            { return used; }
    public LocalDateTime getCreatedAt(){ return createdAt; }

    public void markUsed() { this.used = true; }

    public boolean isExpired() {
        return expiresAt.isBefore(LocalDateTime.now());
    }
}
