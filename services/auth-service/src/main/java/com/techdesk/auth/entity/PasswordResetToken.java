package com.techdesk.auth.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.redis.core.TimeToLive;

// Redis entity for a password reset token — key: "password_reset_token:<token>", TTL: 15 minutes
@RedisHash("password_reset_token")
public class PasswordResetToken {

    @Id
    private String token;

    private String userId;
    private String email;
    private String tenantSchema;
    private boolean used;

    @TimeToLive
    private long ttl = 900L; // 15 minutes in seconds

    // Getters and Setters

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getTenantSchema() { return tenantSchema; }
    public void setTenantSchema(String tenantSchema) { this.tenantSchema = tenantSchema; }

    public boolean isUsed() { return used; }
    public void setUsed(boolean used) { this.used = used; }

    public long getTtl() { return ttl; }
    public void setTtl(long ttl) { this.ttl = ttl; }
}
