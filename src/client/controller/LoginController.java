package client.controller;

import client.Vietnamese;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import client.network.SessionManager;
import client.network.SocketClient;
import common.protocol.ProtocolConstants;

public class LoginController {
    private final SocketClient socketClient;

    public LoginController(SocketClient socketClient) {
        this.socketClient = socketClient;
    }

    public boolean validAddress(String host) {
        if ("localhost".equalsIgnoreCase(host)) return true;
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4 || "0.0.0.0".equals(host)) return false;
        for (String part : parts) {
            if (!part.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(part) > 255) return false;
        }
        return true;
    }

    public void checkConnection(String host) throws IOException {
        socketClient.setServerHost(host);
        try {
            Map<String, Object> response = socketClient.sendRequest(ProtocolConstants.ACTION_PING, null, null);
            if (!Boolean.TRUE.equals(response.get("success")) || !"PONG".equals(response.get("data"))) {
                throw new IOException("Máy chủ không trả lời đúng giao thức.");
            }
        } finally {
            socketClient.close();
        }
    }

    public String validate(String username, String password) {
        if (username == null || username.trim().isEmpty()) {
            return "Nhập tên đăng nhập.";
        }
        if (password == null || password.isEmpty()) {
            return "Nhập mật khẩu.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public String login(String username, String password) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("username", username.trim());
        data.put("password", password);
        Map<String, Object> response = socketClient.sendRequest("LOGIN", null, data);
        Vietnamese.checkSuccess(response);
        Object rawData = response.get("data");
        if (!(rawData instanceof Map)) {
            throw new IOException("Phản hồi đăng nhập không hợp lệ.");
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
