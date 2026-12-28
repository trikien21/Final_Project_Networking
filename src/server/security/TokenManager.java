package server.security;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import common.model.User;
import server.exception.ServerException;

public class TokenManager {
    private static final int TOKEN_BYTES = 32;

    private final Map<String, SessionInfo> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Duration sessionTtl;

    public TokenManager(int sessionTimeoutMinutes) {
        this.sessionTtl = Duration.ofMinutes(Math.max(1, sessionTimeoutMinutes));
    }

    public String createSession(User user) {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiresAt = Instant.now().plus(sessionTtl);
        SessionInfo info = new SessionInfo(
                token,
                user.getUserId(),
                user.getUsername(),
                user.getRole(),
                user.getTenantId(),
                expiresAt
        );
        sessions.put(token, info);
        return token;
    }

    public SessionInfo validateToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            throw ServerException.unauthorized("Vui long dang nhap de thuc hien thao tac nay.");
        }
        String cleanToken = token.trim();
        SessionInfo info = sessions.get(cleanToken);
        if (info == null) {
            throw ServerException.unauthorized("Phien dang nhap khong hop le hoac da dang xuat.");
        }
        if (info.isExpired()) {
            sessions.remove(cleanToken);
            throw ServerException.unauthorized("Phien dang nhap da het han. Vui long dang nhap lai.");
        }
        info.setExpiresAt(Instant.now().plus(sessionTtl));
        return info;
    }

    public void invalidateToken(String token) {
        if (token != null && !token.trim().isEmpty()) {
            sessions.remove(token.trim());
        }
    }

    public void invalidateByUserId(Long userId) {
        if (userId == null) {
            return;
        }
        sessions.entrySet().removeIf(entry -> userId.equals(entry.getValue().getUserId()));
    }

    public int getActiveSessionCount() {
        sessions.entrySet().removeIf(entry -> entry.getValue().isExpired());
        return sessions.size();
    }
}
