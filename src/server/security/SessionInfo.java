package server.security;

import java.time.Instant;

import common.enums.UserRole;

public class SessionInfo {
    private final String token;
    private final Long userId;
    private final String username;
    private final UserRole role;
    private final Long tenantId;
    private volatile Instant expiresAt;

    public SessionInfo(String token, Long userId, String username, UserRole role, Long tenantId, Instant expiresAt) {
        this.token = token;
        this.userId = userId;
        this.username = username;
        this.role = role;
        this.tenantId = tenantId;
        this.expiresAt = expiresAt;
    }

    public String getToken() {
        return token;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public UserRole getRole() {
        return role;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean isTenant() {
        return role == UserRole.TENANT;
    }
}
