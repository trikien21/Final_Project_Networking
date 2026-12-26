package client.controller;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import client.network.SessionManager;
import client.network.SocketClient;

public class LoginController {
    private final SocketClient socketClient;

    public LoginController(SocketClient socketClient) {
        this.socketClient = socketClient;
    }

    public String validate(String username, String password) {
        if (username == null || username.trim().isEmpty()) {
            return "Vui long nhap ten dang nhap";
        }
        if (password == null || password.isEmpty()) {
            return "Vui long nhap mat khau";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public String login(String username, String password) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("username", username.trim());
        data.put("password", password);
        Map<String, Object> response = socketClient.sendRequest("LOGIN", null, data);
        boolean success = Boolean.TRUE.equals(response.get("success"));
        String message = response.get("message") != null
                ? String.valueOf(response.get("message"))
                : "Dang nhap that bai.";
        if (!success) {
            throw new IOException(message);
        }
        Object rawData = response.get("data");
        if (!(rawData instanceof Map)) {
            throw new IOException("Du lieu phan hoi dang nhap khong hop le.");
        }
        Map<String, Object> payload = (Map<String, Object>) rawData;
        String token = payload.get("token") != null ? String.valueOf(payload.get("token")) : "";
        Map<String, Object> userMap = payload.get("user") instanceof Map
                ? (Map<String, Object>) payload.get("user")
                : payload;
        Long userId = toLong(userMap.get("userId"));
        String loggedUsername = userMap.get("username") != null
                ? String.valueOf(userMap.get("username"))
                : username.trim();
        String role = userMap.get("role") != null
                ? String.valueOf(userMap.get("role"))
                : "TENANT";
        Long tenantId = toLong(userMap.get("tenantId"));
        SessionManager.getInstance().setSession(token, userId, loggedUsername, role, tenantId);
        return role;
    }

    public void logout() {
        try {
            String token = SessionManager.getInstance().getToken();
            if (socketClient.isConnected() && token != null && !token.isEmpty()) {
                socketClient.sendRequest("LOGOUT", token, null);
            }
        } catch (IOException ignored) {
        } finally {
            SessionManager.getInstance().clear();
            socketClient.close();
        }
    }

    private Long toLong(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof String) {
            try {
                return Long.parseLong(((String) value).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}
