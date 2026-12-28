package client.controller;

import client.Vietnamese;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SessionManager;
import client.network.SocketClient;

public class TenantPortalController {
    private final SocketClient socketClient;

    public TenantPortalController(SocketClient socketClient) {
        this.socketClient = socketClient;
    }

    // Nhắc trước 3 ngày, ưu tiên hóa đơn có hạn sớm nhất.
    public static String paymentReminder(List<Map<String, Object>> invoices, LocalDate today) {
        LocalDate earliest = null;
        String code = "";
        int count = 0;
        for (Map<String, Object> invoice : invoices) {
            Object status = invoice.get("status");
            if (!"ISSUED".equals(status) && !"PARTIALLY_PAID".equals(status)) continue;
            LocalDate due = LocalDate.parse(invoice.get("dueDate").toString());
            if (due.isAfter(today.plusDays(3))) continue;
            count++;
            if (earliest == null || due.isBefore(earliest)) {
                earliest = due;
                code = invoice.get("invoiceCode").toString();
            }
        }
        if (count == 0) return "";
        String note = earliest.isBefore(today) ? "đã quá hạn" : "đến hạn";
        return "Có " + count + " hóa đơn cần thanh toán. " + code + " " + note
                + " ngày " + earliest + ". Xem mục Hóa đơn.";
    }

    private boolean isDemoMode() {
        return "DEMO_TOKEN".equals(SessionManager.getInstance().getToken());
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getMyProfile() throws IOException {
        if (isDemoMode()) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("fullName", "Nguyễn Văn An");
            p.put("nationalId", "079200012345");
            p.put("phone", "0909123456");
            p.put("email", "an.nguyen@gmail.com");
            p.put("roomCode", "P101");
            p.put("floor", 1);
            p.put("areaM2", "20.5");
            p.put("monthlyRent", "3000000");
            p.put("contractCode", "HD-2026-001");
            p.put("contractStatus", "ACTIVE");
            return p;
        }
        Map<String, Object> res = socketClient.sendRequest("GET_MY_PROFILE", getToken(), null);
        Vietnamese.checkSuccess(res);
        Object data = res.get("data");
        return data instanceof Map ? (Map<String, Object>) data : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getMyContracts() throws IOException {
        if (isDemoMode()) {
            List<Map<String, Object>> list = new ArrayList<>();
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("contractCode", "HD-2026-001");
            c.put("roomCode", "P101");
            c.put("startDate", "2026-01-01");
            c.put("endDate", "2026-12-31");
            c.put("monthlyRent", new BigDecimal("3000000"));
            c.put("depositAmount", new BigDecimal("3000000"));
            c.put("paymentDueDay", 5);
            c.put("status", "ACTIVE");
            list.add(c);
            return list;
        }
        Map<String, Object> res = socketClient.sendRequest("GET_MY_CONTRACTS", getToken(), null);
        Vietnamese.checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getMyInvoices() throws IOException {
        if (isDemoMode()) {
            return new InvoiceController(socketClient).getAllInvoices().stream()
                    .filter(inv -> !"DRAFT".equals(inv.get("status")) && inv.get("issuedDate") != null)
                    .toList();
        }
        Map<String, Object> res = socketClient.sendRequest("GET_MY_INVOICES", getToken(), null);
        Vietnamese.checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    public List<Map<String, Object>> getMyInvoiceDetails(Long invoiceId) throws IOException {
        return new InvoiceController(socketClient).getInvoiceDetails(invoiceId);
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getMyPayments() throws IOException {
        if (isDemoMode()) {
            return new PaymentController(socketClient).getAllPayments();
        }
        Map<String, Object> res = socketClient.sendRequest("GET_MY_PAYMENTS", getToken(), null);
        Vietnamese.checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    private String getToken() {
        return SessionManager.getInstance().getToken();
    }


}
