package client.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SessionManager;
import client.network.SocketClient;

public class ContractController {
    private final SocketClient socketClient;

    private final List<Map<String, Object>> demoContracts = new ArrayList<>();
    private long demoNextId = 1;

    public ContractController(SocketClient socketClient) {
        this.socketClient = socketClient;
        initDemoData();
    }

    private void initDemoData() {
        demoContracts.add(createDemoContract(
                "HD-2026-001", 1L, "P101", 101L, "Nguyen Van An",
                "2026-01-01", "2026-12-31", "3000000", "3000000", 5, "ACTIVE",
                "Thanh toan tien phong truoc ngay 5 hang thang."));
        demoContracts.add(createDemoContract(
                "HD-2026-002", 2L, "P102", 102L, "Tran Thi Binh",
                "2026-06-01", "2027-05-31", "2700000", "2700000", 5, "DRAFT",
                "Hop dong nhap cho xac nhan."));
    }

    private Map<String, Object> createDemoContract(
            String code, Long roomId, String roomCode, Long tenantId, String tenantName,
            String startDate, String endDate, String rent, String deposit,
            int dueDay, String status, String terms) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("contractId", demoNextId++);
        c.put("contractCode", code);
        c.put("roomId", roomId);
        c.put("roomCode", roomCode);
        c.put("tenantId", tenantId);
        c.put("tenantName", tenantName);
        c.put("startDate", startDate);
        c.put("endDate", endDate);
        c.put("monthlyRent", new BigDecimal(rent));
        c.put("depositAmount", new BigDecimal(deposit));
        c.put("paymentDueDay", dueDay);
        c.put("status", status);
        c.put("terms", terms);
        return c;
    }

    private boolean isDemoMode() {
        return "DEMO_TOKEN".equals(SessionManager.getInstance().getToken());
    }

    public String validate(
            String contractCode, String roomIdStr, String tenantIdStr,
            String startDateStr, String endDateStr,
            String monthlyRentStr, String depositStr, String dueDayStr) {
        if (contractCode == null || contractCode.trim().isEmpty()) {
            return "Vui long nhap ma hop dong (vi du: HD-2026-003).";
        }
        try {
            long roomId = Long.parseLong(roomIdStr.trim());
            if (roomId <= 0) {
                return "Ma ID phong phai la so nguyen duong.";
            }
        } catch (Exception e) {
            return "Ma ID phong khong hop le.";
        }
        try {
            long tenantId = Long.parseLong(tenantIdStr.trim());
            if (tenantId <= 0) {
                return "Ma ID nguoi thue phai la so nguyen duong.";
            }
        } catch (Exception e) {
            return "Ma ID nguoi thue khong hop le.";
        }

        LocalDate startDate;
        LocalDate endDate;
        try {
            startDate = LocalDate.parse(startDateStr.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            return "Ngay bat dau phai dung dinh dang yyyy-MM-dd.";
        }
        try {
            endDate = LocalDate.parse(endDateStr.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            return "Ngay ket thuc phai dung dinh dang yyyy-MM-dd.";
        }
        if (endDate.isBefore(startDate)) {
            return "Ngay ket thuc khong duoc truoc ngay bat dau (DB-02).";
        }

        try {
            BigDecimal rent = new BigDecimal(monthlyRentStr.trim());
            if (rent.compareTo(BigDecimal.ZERO) < 0) {
                return "Gia thue hang thang khong duoc am.";
            }
        } catch (Exception e) {
            return "Gia thue hang thang khong hop le.";
        }
        try {
            BigDecimal deposit = new BigDecimal(depositStr.trim());
            if (deposit.compareTo(BigDecimal.ZERO) < 0) {
                return "Tien dat coc khong duoc am.";
            }
        } catch (Exception e) {
            return "Tien dat coc khong hop le.";
        }
        try {
            int dueDay = Integer.parseInt(dueDayStr.trim());
            if (dueDay < 1 || dueDay > 28) {
                return "Ngay den han hang thang phai tu 1 den 28.";
            }
        } catch (Exception e) {
            return "Ngay den han phai la so nguyen tu 1 den 28.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllContracts() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(demoContracts);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_ALL_CONTRACTS", getToken(), null);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    public List<Map<String, Object>> searchContracts(String keyword, String status) throws IOException {
        List<Map<String, Object>> all = getAllContracts();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        String st = (status == null || "TAT CA".equals(status)) ? "" : status;

        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> c : all) {
            String code = String.valueOf(c.getOrDefault("contractCode", "")).toLowerCase();
            String room = String.valueOf(c.getOrDefault("roomCode", c.getOrDefault("roomId", ""))).toLowerCase();
            String tenant = String.valueOf(c.getOrDefault("tenantName", c.getOrDefault("tenantId", ""))).toLowerCase();
            String cStatus = String.valueOf(c.getOrDefault("status", ""));

            boolean matchKw = kw.isEmpty() || code.contains(kw) || room.contains(kw) || tenant.contains(kw);
            boolean matchSt = st.isEmpty() || st.equals(cStatus);
            if (matchKw && matchSt) {
                filtered.add(c);
            }
        }
        return filtered;
    }

    public String createContract(Map<String, Object> data) throws IOException {
        if (isDemoMode()) {
            String newCode = String.valueOf(data.get("contractCode"));
            for (Map<String, Object> c : demoContracts) {
                if (newCode.equalsIgnoreCase(String.valueOf(c.get("contractCode")))) {
                    throw new IOException("Ma hop dong " + newCode + " da ton tai.");
                }
            }
            if ("ACTIVE".equals(data.get("status"))) {
                checkDemoOverlap(null, toLong(data.get("roomId")),
                        String.valueOf(data.get("startDate")), String.valueOf(data.get("endDate")));
            }
            Map<String, Object> copy = new LinkedHashMap<>(data);
            copy.put("contractId", demoNextId++);
            copy.put("roomCode", "P#" + copy.get("roomId"));
            copy.put("tenantName", "Tenant#" + copy.get("tenantId"));
            demoContracts.add(copy);
            return "Tao hop dong thanh cong (Demo).";
        }
        Map<String, Object> res = socketClient.sendRequest("CREATE_CONTRACT", getToken(), data);
        checkSuccess(res);
        return getMessage(res, "Tao hop dong thanh cong.");
    }

    public String updateContract(Long contractId, Map<String, Object> data) throws IOException {
        if (isDemoMode()) {
            if ("ACTIVE".equals(data.get("status"))) {
                checkDemoOverlap(contractId, toLong(data.get("roomId")),
                        String.valueOf(data.get("startDate")), String.valueOf(data.get("endDate")));
            }
            for (Map<String, Object> c : demoContracts) {
                if (contractId.equals(toLong(c.get("contractId")))) {
                    c.putAll(data);
                    c.put("contractId", contractId);
                    return "Cap nhat hop dong thanh cong (Demo).";
                }
            }
            throw new IOException("Khong tim thay hop dong.");
        }
        Map<String, Object> payload = new LinkedHashMap<>(data);
        payload.put("contractId", contractId);
        Map<String, Object> res = socketClient.sendRequest("UPDATE_CONTRACT", getToken(), payload);
        checkSuccess(res);
        return getMessage(res, "Cap nhat hop dong thanh cong.");
    }

    public String changeStatus(Long contractId, String action, String targetStatus) throws IOException {
        if (isDemoMode()) {
            for (Map<String, Object> c : demoContracts) {
                if (contractId.equals(toLong(c.get("contractId")))) {
                    if ("ACTIVE".equals(targetStatus)) {
                        checkDemoOverlap(contractId, toLong(c.get("roomId")),
                                String.valueOf(c.get("startDate")), String.valueOf(c.get("endDate")));
                    }
                    c.put("status", targetStatus);
                    return "Da chuyen hop dong sang trang thai " + targetStatus + " (Demo).";
                }
            }
            throw new IOException("Khong tim thay hop dong.");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("contractId", contractId);
        Map<String, Object> res = socketClient.sendRequest(action, getToken(), payload);
        checkSuccess(res);
        return getMessage(res, "Cap nhat trang thai hop dong thanh cong.");
    }

    private void checkDemoOverlap(Long ignoreContractId, Long roomId, String startStr, String endStr)
            throws IOException {
        LocalDate start = LocalDate.parse(startStr);
        LocalDate end = LocalDate.parse(endStr);
        for (Map<String, Object> c : demoContracts) {
            if (!"ACTIVE".equals(c.get("status"))) {
                continue;
            }
            if (ignoreContractId != null && ignoreContractId.equals(toLong(c.get("contractId")))) {
                continue;
            }
            if (roomId != null && roomId.equals(toLong(c.get("roomId")))) {
                LocalDate existStart = LocalDate.parse(String.valueOf(c.get("startDate")));
                LocalDate existEnd = LocalDate.parse(String.valueOf(c.get("endDate")));
                if (!end.isBefore(existStart) && !start.isAfter(existEnd)) {
                    throw new IOException("Phong nay da co hop dong ACTIVE trung khoang thoi gian (DB-03).");
                }
            }
        }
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