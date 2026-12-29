package client.controller;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import client.network.SocketClient;

public class UserController {
    private final SocketClient socketClient;

    public UserController(SocketClient socketClient) {
        this.socketClient = socketClient;
    }

    public String validateCreate(String username, String password, String role, String tenantIdStr) {
        if (username == null || username.trim().length() < 3) {
            return "Tên đăng nhập phải có ít nhất 3 ký tự.";
        }
        if (password == null || password.length() < 6) {
            return "Mật khẩu phải có ít nhất 6 ký tự.";
        }
        if ("ADMIN".equals(role)) {
            if (tenantIdStr != null && !tenantIdStr.trim().isEmpty()) {
                return "Tài khoản quản trị không được gắn với người thuê.";
            }
        } else {
            try {
                if (Long.parseLong(tenantIdStr.trim()) <= 0) {
                    return "Tài khoản người thuê cần ID người thuê lớn hơn 0.";
                }
            } catch (Exception e) {
                return "Nhập ID người thuê hợp lệ.";
            }
        }
        return null;
    }

    public List<Map<String, Object>> getAllUsers() throws IOException {
        return socketClient.requestList("GET_ALL_USERS", null);
    }

    public String createUser(Map<String, Object> data) throws IOException {
        socketClient.request("CREATE_USER", data);
        return "Đã tạo tài khoản.";
    }

    public String updateStatus(Long userId, String status) throws IOException {
        socketClient.request("UPDATE_USER_STATUS", Map.of("userId", userId, "status", status));
        return "Đã cập nhật trạng thái tài khoản.";
    }

    public String resetPassword(Long userId, String newPassword) throws IOException {
        if (newPassword == null || newPassword.length() < 6) {
            throw new IOException("Mật khẩu mới phải có ít nhất 6 ký tự.");
        }
        socketClient.request("RESET_PASSWORD", Map.of("userId", userId, "newPassword", newPassword));
        return "Đã đặt lại mật khẩu.";
    }
}
