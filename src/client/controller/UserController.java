package client.controller;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SessionManager;
import client.network.SocketClient;

public class UserController {
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final SocketClient socketClient;

    private final List<Map<String, Object>> demoUsers = new ArrayList<>();
    private long demoNextId = 1;

    public UserController(SocketClient socketClient) {
        this.socketClient = socketClient;
        initDemoData();
    }

    private void initDemoData() {
        demoUsers.add(createDemoUser("admin", "ADMIN", null, "ACTIVE"));
        demoUsers.add(createDemoUser("tenant_an", "TENANT", 101L, "ACTIVE"));
        demoUsers.add(createDemoUser("tenant_binh", "TENANT", 102L, "LOCKED"));
    }

    private Map<String, Object> createDemoUser(String username, String role, Long tenantId, String status) {
        Map<String, Object> u = new LinkedHashMap<>();
        u.put("userId", demoNextId++);
        u.put("username", username);
        u.put("role", role);
        u.put("tenantId", tenantId);
        u.put("status", status);
        u.put("createdAt", LocalDateTime.now().format(DT_FMT));
        return u;
    }

    private boolean isDemoMode() {
        return "DEMO_TOKEN".equals(SessionManager.getInstance().getToken());
    }

    public String validateCreate(String username, String password, String role, String tenantIdStr) {
        if (username == null || username.trim().length() < 3) {
            return "Ten dang nhap phai co it nhat 3 ky tu.";
        }
        if (password == null || password.length() < 6) {
            return "Mat khau phai co it nhat 6 ky tu.";
        }
        if ("ADMIN".equals(role)) {
            if (tenantIdStr != null && !tenantIdStr.trim().isEmpty()) {
                return "Tai khoan ADMIN khong duoc gan Tenant ID.";
            }
        } else {
            try {
                if (Long.parseLong(tenantIdStr.trim()) <= 0) {
                    return "Tai khoan TENANT bat buoc phai co Tenant ID > 0.";
                }
            } catch (Exception e) {
                return "Tai khoan TENANT bat buoc phai nhap Tenant ID hop le.";
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllUsers() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(demoUsers);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_ALL_USERS", getToken(), null);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    public List<Map<String, Object>> searchUsers(String keyword, String roleFilter) throws IOException {
        List<Map<String, Object>> all = getAllUsers();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        String role = (roleFilter == null || "TAT CA".equals(roleFilter)) ? "" : roleFilter;

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> u : all) {
            String uname = String.valueOf(u.getOrDefault("username", "")).toLowerCase();
            String uRole = String.valueOf(u.getOrDefault("role", ""));
            boolean matchKw = kw.isEmpty() || uname.contains(kw);
            boolean matchRole = role.isEmpty() || role.equals(uRole);
            if (matchKw && matchRole) {
                result.add(u);
            }
        }
        return result;
    }

    public String createUser(Map<String, Object> data) throws IOException {
        if (isDemoMode()) {
            String uname = String.valueOf(data.get("username"));
            Long tenantId = toLong(data.get("tenantId"));
            for (Map<String, Object> u : demoUsers) {
                if (uname.equalsIgnoreCase(String.valueOf(u.get("username")))) {
                    throw new IOException("Ten dang nhap " + uname + " da ton tai.");
                }
                if (tenantId != null && tenantId.equals(toLong(u.get("tenantId")))) {
                    throw new IOException("Nguoi thue ID " + tenantId + " da co tai khoan lien ket.");
                }
            }
            demoUsers.add(createDemoUser(
                    uname,
                    String.valueOf(data.get("role")),
                    tenantId,
                    String.valueOf(data.getOrDefault("status", "ACTIVE"))
            ));
            return "Tao tai khoan thanh cong (Demo).";
        }
        Map<String, Object> res = socketClient.sendRequest("CREATE_USER", getToken(), data);
        checkSuccess(res);
        return getMessage(res, "Tao tai khoan thanh cong.");
    }

    public String updateStatus(Long userId, String status) throws IOException {
        if (isDemoMode()) {
            for (Map<String, Object> u : demoUsers) {
                if (userId.equals(toLong(u.get("userId")))) {
                    u.put("status", status);
                    return "Da doi trang thai tai khoan sang " + status + " (Demo).";
                }
            }
            throw new IOException("Khong tim thay tai khoan.");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", userId);
        payload.put("status", status);
        Map<String, Object> res = socketClient.sendRequest("UPDATE_USER_STATUS", getToken(), payload);
        checkSuccess(res);
        return getMessage(res, "Cap nhat trang thai tai khoan thanh cong.");
    }

    public String resetPassword(Long userId, String newPassword) throws IOException {
        if (newPassword == null || newPassword.length() < 6) {
            throw new IOException("Mat khau moi phai co it nhat 6 ky tu.");
        }
        if (isDemoMode()) {
            return "Da dat lai mat khau cho User ID " + userId + " thanh cong (Demo).";
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", userId);
        payload.put("newPassword", newPassword);
        Map<String, Object> res = socketClient.sendRequest("RESET_PASSWORD", getToken(), payload);
        checkSuccess(res);
        return getMessage(res, "Dat lai mat khau thanh cong.");
    }

    private String getToken() {
        return SessionManager.getInstance().getToken();
    }

    private void checkSuccess(Map<String, Object> res) throws IOException {
        if (!Boolean.TRUE.equals(res.get("success"))) {
            throw new IOException(getMessage(res, "Thao tac that bai."));
        }
    }

    private String getMessage(Map<String, Object> res, String defaultMsg) {
        return res.get("message") != null ? String.valueOf(res.get("message")) : defaultMsg;
    }

    private Long toLong(Object val) {
        if (val instanceof Number) {
            return ((Number) val).longValue();
        }
        if (val instanceof String) {
            try {
                return Long.parseLong(((String) val).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}
