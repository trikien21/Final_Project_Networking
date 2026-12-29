package client.controller;

import client.Vietnamese;

import java.io.IOException;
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

    public String login(String username, String password) throws IOException {
        Map<String, Object> data = Map.of("username", username.trim(), "password", password);
        Map<String, Object> response = socketClient.sendRequest("LOGIN", null, data);
        Vietnamese.checkSuccess(response);
        // Server trả về mã phiên và thông tin tài khoản để mở đúng màn hình.
        if (!(response.get("data") instanceof Map<?, ?> payload)
                || !(payload.get("token") instanceof String token) || token.isBlank()
                || !(payload.get("user") instanceof Map<?, ?> user)
                || !(user.get("role") instanceof String role)
                || !("ADMIN".equals(role) || "TENANT".equals(role))) {
            throw new IOException("Phản hồi đăng nhập không hợp lệ.");
        }
        String name = user.get("username") instanceof String value ? value : username.trim();
        SessionManager.getInstance().setSession(token, name);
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
}
