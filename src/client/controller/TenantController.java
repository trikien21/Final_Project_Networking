package client.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SessionManager;
import client.network.SocketClient;

public class TenantController {
    private final SocketClient socketClient;

    private final List<Map<String, Object>> demoTenants = new ArrayList<>();
    private long demoNextId = 101;

    public TenantController(SocketClient socketClient) {
        this.socketClient = socketClient;
        initDemoData();
    }

    private void initDemoData() {
        demoTenants.add(createDemoTenant("Nguyen Van An", "079200012345", "0909123456",
                "an.nguyen@gmail.com", "2002-05-14", "Quan 1, TP.HCM", "ACTIVE"));
        demoTenants.add(createDemoTenant("Tran Thi Binh", "079301067890", "0912345678",
                "binh.tran@gmail.com", "2001-11-20", "Thu Duc, TP.HCM", "ACTIVE"));
        demoTenants.add(createDemoTenant("Le Hoang Cuong", "079199054321", "0987654321",
                "cuong.le@gmail.com", "1999-08-03", "Binh Thanh, TP.HCM", "INACTIVE"));
    }

    private Map<String, Object> createDemoTenant(
            String fullName, String nationalId, String phone, String email,
            String dob, String address, String status) {
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("tenantId", demoNextId++);
        t.put("fullName", fullName);
        t.put("nationalId", nationalId);
        t.put("phone", phone);
        t.put("email", email);
        t.put("dateOfBirth", dob);
        t.put("address", address);
        t.put("status", status);
        return t;
    }

    private boolean isDemoMode() {
        return "DEMO_TOKEN".equals(SessionManager.getInstance().getToken());
    }

    public String validate(String fullName, String phone, String email, String dobStr) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "Vui long nhap ho ten nguoi thue.";
        }
        if (phone == null || !phone.trim().matches("\\d{9,15}")) {
            return "So dien thoai phai gom 9 den 15 chu so.";
        }
        if (email != null && !email.trim().isEmpty() && !email.trim().contains("@")) {
            return "Dia chi email khong hop le.";
        }
        if (dobStr != null && !dobStr.trim().isEmpty()) {
            try {
                LocalDate.parse(dobStr.trim());
            } catch (DateTimeParseException e) {
                return "Ngay sinh phai dung dinh dang yyyy-MM-dd (vi du: 2002-05-14).";
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllTenants() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(demoTenants);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_ALL_TENANTS", getToken(), null);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> searchTenants(String keyword, String status) throws IOException {
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        String st = (status == null || "TAT CA".equals(status)) ? "" : status;

        if (isDemoMode()) {
            List<Map<String, Object>> result = new ArrayList<>();
            for (Map<String, Object> t : demoTenants) {
                String name = String.valueOf(t.getOrDefault("fullName", "")).toLowerCase();
                String phone = String.valueOf(t.getOrDefault("phone", "")).toLowerCase();
                String nid = String.valueOf(t.getOrDefault("nationalId", "")).toLowerCase();
                String tStatus = String.valueOf(t.getOrDefault("status", ""));

                boolean matchKw = kw.isEmpty() || name.contains(kw) || phone.contains(kw) || nid.contains(kw);
                boolean matchSt = st.isEmpty() || st.equals(tStatus);
                if (matchKw && matchSt) {
                    result.add(t);
                }
            }
            return result;
        }

        Map<String, Object> filter = new LinkedHashMap<>();
        filter.put("keyword", kw);
        filter.put("status", st);
        Map<String, Object> res = socketClient.sendRequest("SEARCH_TENANTS", getToken(), filter);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    public String addTenant(Map<String, Object> tenantData) throws IOException {
        if (isDemoMode()) {
            Map<String, Object> copy = new LinkedHashMap<>(tenantData);
            copy.put("tenantId", demoNextId++);
            demoTenants.add(copy);
            return "Them nguoi thue thanh cong (Demo).";
        }
        Map<String, Object> res = socketClient.sendRequest("ADD_TENANT", getToken(), tenantData);
        checkSuccess(res);
        return getMessage(res, "Them nguoi thue thanh cong.");
    }

    public String updateTenant(Long tenantId, Map<String, Object> tenantData) throws IOException {
        if (isDemoMode()) {
            for (Map<String, Object> t : demoTenants) {
                if (tenantId.equals(toLong(t.get("tenantId")))) {
                    t.putAll(tenantData);
                    t.put("tenantId", tenantId);
                    return "Cap nhat nguoi thue thanh cong (Demo).";
                }
            }
            throw new IOException("Khong tim thay nguoi thue can cap nhat.");
        }
        Map<String, Object> payload = new LinkedHashMap<>(tenantData);
        payload.put("tenantId", tenantId);
        Map<String, Object> res = socketClient.sendRequest("UPDATE_TENANT", getToken(), payload);
        checkSuccess(res);
        return getMessage(res, "Cap nhat nguoi thue thanh cong.");
    }

    public String deleteTenant(Long tenantId) throws IOException {
        if (isDemoMode()) {
            boolean removed = demoTenants.removeIf(t -> tenantId.equals(toLong(t.get("tenantId"))));
            if (!removed) {
                throw new IOException("Khong tim thay nguoi thue can xoa.");
            }
            return "Xoa nguoi thue thanh cong (Demo).";
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tenantId", tenantId);
        Map<String, Object> res = socketClient.sendRequest("DELETE_TENANT", getToken(), payload);
        checkSuccess(res);
        return getMessage(res, "Xoa nguoi thue thanh cong.");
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
        return null;
    }
}