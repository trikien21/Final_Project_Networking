package client.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SessionManager;
import client.network.SocketClient;

public class DashboardController {
    private final SocketClient socketClient;

    public DashboardController(SocketClient socketClient) {
        this.socketClient = socketClient;
    }

    private boolean isDemoMode() {
        return "DEMO_TOKEN".equals(SessionManager.getInstance().getToken());
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getSummary() throws IOException {
        if (isDemoMode()) {
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("totalRooms", 4);
            summary.put("availableRooms", 2);
            summary.put("occupiedRooms", 1);
            summary.put("activeContracts", 1);
            summary.put("totalRevenue", new BigDecimal("1000000"));
            summary.put("overdueCount", 1);
            return summary;
        }
        Map<String, Object> res = socketClient.sendRequest("GET_DASHBOARD_SUMMARY", getToken(), null);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof Map ? (Map<String, Object>) data : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getOverdueInvoices() throws IOException {
        if (isDemoMode()) {
            List<Map<String, Object>> list = new ArrayList<>();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("invoiceCode", "INV-202611-001");
            row.put("fullName", "Nguyen Van An");
            row.put("phone", "0909123456");
            row.put("dueDate", "2026-12-05");
            row.put("totalAmount", new BigDecimal("3593250.00"));
            row.put("paidAmount", new BigDecimal("1000000.00"));
            row.put("remainingAmount", new BigDecimal("2593250.00"));
            list.add(row);
            return list;
        }
        Map<String, Object> res = socketClient.sendRequest("GET_OVERDUE_INVOICES", getToken(), null);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    private String getToken() {
        return SessionManager.getInstance().getToken();
    }

    private void checkSuccess(Map<String, Object> res) throws IOException {
        if (!Boolean.TRUE.equals(res.get("success"))) {
            String msg = res.get("message") != null ? String.valueOf(res.get("message")) : "Khong tai duoc thong ke.";
            throw new IOException(msg);
        }
    }
}
