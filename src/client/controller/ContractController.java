package client.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SocketClient;

public class ContractController {
    private final SocketClient socketClient;

    public ContractController(SocketClient socketClient) {
        this.socketClient = socketClient;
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

    public List<Map<String, Object>> getAllContracts() throws IOException {
        return socketClient.requestList("GET_ALL_CONTRACTS", null);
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
        socketClient.request("CREATE_CONTRACT", data);
        return "Đã tạo hợp đồng.";
    }

    public String updateContract(Long contractId, Map<String, Object> data) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>(data);
        payload.put("contractId", contractId);
        socketClient.request("UPDATE_CONTRACT", payload);
        return "Đã cập nhật hợp đồng.";
    }

    public String changeStatus(Long contractId, String action) throws IOException {
        socketClient.request(action, Map.of("contractId", contractId));
        return "Đã cập nhật trạng thái hợp đồng.";
    }
}
