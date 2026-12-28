package client.controller;

import client.Vietnamese;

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
                "HD-2026-001", 1L, "P101", 101L, "Nguyễn Văn An",
                "2026-01-01", "2026-12-31", "3000000", "3000000", 5, "ACTIVE",
                "Thanh toán tiền phòng trước ngày 5 hằng tháng."));
        demoContracts.add(createDemoContract(
                "HD-2026-002", 2L, "P102", 102L, "Trần Thị Bình",
                "2026-06-01", "2027-05-31", "2700000", "2700000", 5, "DRAFT",
                "Hợp đồng nháp chờ xác nhận."));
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
            return "Nhập mã hợp đồng, ví dụ HD-2026-003.";
        }
        try {
            long roomId = Long.parseLong(roomIdStr.trim());
            if (roomId <= 0) {
                return "ID phòng phải là số nguyên dương.";
            }
        } catch (Exception e) {
            return "ID phòng không hợp lệ.";
        }
        try {
            long tenantId = Long.parseLong(tenantIdStr.trim());
            if (tenantId <= 0) {
                return "ID người thuê phải là số nguyên dương.";
            }
        } catch (Exception e) {
            return "ID người thuê không hợp lệ.";
        }

        LocalDate startDate;
        LocalDate endDate;
        try {
            startDate = LocalDate.parse(startDateStr.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            return "Ngày bắt đầu phải có dạng yyyy-MM-dd.";
        }
        try {
            endDate = LocalDate.parse(endDateStr.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            return "Ngày kết thúc phải có dạng yyyy-MM-dd.";
        }
        if (endDate.isBefore(startDate)) {
            return "Ngày kết thúc không được trước ngày bắt đầu.";
        }

        try {
            BigDecimal rent = new BigDecimal(monthlyRentStr.trim());
            if (rent.compareTo(BigDecimal.ZERO) < 0) {
                return "Tiền thuê hằng tháng không được âm.";
            }
        } catch (Exception e) {
            return "Tiền thuê hằng tháng không hợp lệ.";
        }
        try {
            BigDecimal deposit = new BigDecimal(depositStr.trim());
            if (deposit.compareTo(BigDecimal.ZERO) < 0) {
                return "Tiền đặt cọc không được âm.";
            }
        } catch (Exception e) {
            return "Tiền đặt cọc không hợp lệ.";
        }
        try {
            int dueDay = Integer.parseInt(dueDayStr.trim());
            if (dueDay < 1 || dueDay > 28) {
                return "Ngày thanh toán phải từ 1 đến 28.";
            }
        } catch (Exception e) {
            return "Nhập ngày thanh toán là số nguyên từ 1 đến 28.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllContracts() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(demoContracts);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_ALL_CONTRACTS", getToken(), null);
        Vietnamese.checkSuccess(res);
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
                    throw new IOException("Mã hợp đồng " + newCode + " đã tồn tại.");
                }
            }
            if ("ACTIVE".equals(data.get("status"))) {
                checkDemoOverlap(null, toLong(data.get("roomId")),
                        String.valueOf(data.get("startDate")), String.valueOf(data.get("endDate")));
            }
            Map<String, Object> copy = new LinkedHashMap<>(data);
            copy.put("contractId", demoNextId++);
            copy.put("roomCode", "Phòng số " + copy.get("roomId"));
            copy.put("tenantName", "Người thuê số " + copy.get("tenantId"));
            demoContracts.add(copy);
            return "Đã tạo hợp đồng (xem thử).";
        }
        Map<String, Object> res = socketClient.sendRequest("CREATE_CONTRACT", getToken(), data);
        Vietnamese.checkSuccess(res);
        return "Đã tạo hợp đồng.";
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
                    return "Đã cập nhật hợp đồng (xem thử).";
                }
            }
            throw new IOException("Không tìm thấy hợp đồng.");
        }
        Map<String, Object> payload = new LinkedHashMap<>(data);
        payload.put("contractId", contractId);
        Map<String, Object> res = socketClient.sendRequest("UPDATE_CONTRACT", getToken(), payload);
        Vietnamese.checkSuccess(res);
        return "Đã cập nhật hợp đồng.";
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
                    return "Trạng thái hợp đồng mới: " + Vietnamese.label(targetStatus) + " (xem thử).";
                }
            }
            throw new IOException("Không tìm thấy hợp đồng.");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("contractId", contractId);
        Map<String, Object> res = socketClient.sendRequest(action, getToken(), payload);
        Vietnamese.checkSuccess(res);
        return "Đã cập nhật trạng thái hợp đồng.";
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
                    throw new IOException("Phòng đã có hợp đồng hiệu lực trong khoảng thời gian này.");
                }
            }
        }
    }

    private String getToken() {
        return SessionManager.getInstance().getToken();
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