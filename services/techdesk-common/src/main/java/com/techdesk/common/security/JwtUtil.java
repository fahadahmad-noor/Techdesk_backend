package com.techdesk.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

// Read-only JWT parser — consuming services never issue tokens
@Component("commonJwtUtil")
public class JwtUtil {

    private final SecretKey signingKey;

    public JwtUtil(@Value("${jwt.secret}") String secret) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractUserId(String token) {
        return extractAllClaims(token).getSubject();
    }

    public String extractRole(String token) {
        return extractAllClaims(token).get("role", String.class);
    }

    // tenantId claim holds the schema name — set by auth-service at login
    public String extractTenantId(String token) {
        return extractAllClaims(token).get("tenantId", String.class);
    }

    // Distinguishes "access" from "refresh" tokens
    public String extractType(String token) {
        return extractAllClaims(token).get("type", String.class);
    }
}
