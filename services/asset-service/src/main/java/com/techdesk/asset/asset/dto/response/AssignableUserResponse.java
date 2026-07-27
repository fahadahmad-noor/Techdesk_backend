package com.techdesk.asset.asset.dto.response;

import com.techdesk.asset.asset.entity.AssetUser;

import java.util.UUID;

// Minimal user shape for the assign-asset employee picker — intentionally just enough to
// display and select someone (id/name/email/role), served from asset-service's own read-only
// mirror of the users table so the frontend never needs cross-service USER_VIEW permission.
public record AssignableUserResponse(UUID id, String fullName, String email, String role) {

    public static AssignableUserResponse from(AssetUser u) {
        return new AssignableUserResponse(u.getId(), u.getFullName(), u.getEmail(), u.getRole());
    }
}
