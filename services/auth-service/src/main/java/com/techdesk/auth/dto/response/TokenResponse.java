package com.techdesk.auth.dto.response;

public class TokenResponse {

    private String accessToken;
    private String refreshToken;
    private String tokenType = "Bearer";
    private long expiresIn = 900L;  // 15 minutes in seconds
    // True when the account holds a provisioning-time temporary password — the client
    // must force a password change before letting the user into the app.
    private boolean mustChangePassword = false;

    public TokenResponse(String accessToken, String refreshToken) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
    }

    public TokenResponse(String accessToken, String refreshToken, boolean mustChangePassword) {
        this(accessToken, refreshToken);
        this.mustChangePassword = mustChangePassword;
    }

    public String getAccessToken() { return accessToken; }
    public String getRefreshToken() { return refreshToken; }
    public String getTokenType() { return tokenType; }
    public long getExpiresIn() { return expiresIn; }
    public boolean isMustChangePassword() { return mustChangePassword; }
}
