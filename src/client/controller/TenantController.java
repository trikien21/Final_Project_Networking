package client.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SocketClient;

public class TenantController {
    private final SocketClient socketClient;

    public TenantController(SocketClient socketClient) {
        this.socketClient = socketClient;
    }

    public String validate(String fullName, String phone, String email, String dobStr) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "Nhập họ tên người thuê.";
        }
        if (phone == null || !phone.trim().matches("\\d{9,15}")) {
            return "Số điện thoại phải gồm 9 đến 15 chữ số.";
        }
        if (email != null && !email.trim().isEmpty() && !email.trim().contains("@")) {
            return "Địa chỉ email không hợp lệ.";
        }
        if (dobStr != null && !dobStr.trim().isEmpty()) {
            try {
                LocalDate.parse(dobStr.trim());
            } catch (DateTimeParseException e) {
                return "Ngày sinh phải có dạng yyyy-MM-dd, ví dụ 2002-05-14.";
            }
        }
        return null;
    }

    public List<Map<String, Object>> getAllTenants() throws IOException {
        return socketClient.requestList("GET_ALL_TENANTS", null);
    }

    public List<Map<String, Object>> searchTenants(String keyword, String status) throws IOException {
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        String st = (status == null || "TAT CA".equals(status)) ? "" : status;

        return socketClient.requestList("SEARCH_TENANTS", Map.of("keyword", kw, "status", st));
    }

    public String addTenant(Map<String, Object> tenantData) throws IOException {
        socketClient.request("ADD_TENANT", tenantData);
        return "Đã thêm người thuê.";
    }

    public String updateTenant(Long tenantId, Map<String, Object> tenantData) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>(tenantData);
        payload.put("tenantId", tenantId);
        socketClient.request("UPDATE_TENANT", payload);
        return "Đã cập nhật người thuê.";
    }

    public String deleteTenant(Long tenantId) throws IOException {
        socketClient.request("DELETE_TENANT", Map.of("tenantId", tenantId));
        return "Đã xóa người thuê.";
    }
}
