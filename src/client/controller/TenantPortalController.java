package client.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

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

    public Map<String, Object> getMyProfile() throws IOException {
        return socketClient.requestMap("GET_MY_PROFILE", null);
    }

    public List<Map<String, Object>> getMyContracts() throws IOException {
        return socketClient.requestList("GET_MY_CONTRACTS", null);
    }

    public List<Map<String, Object>> getMyInvoices() throws IOException {
        return socketClient.requestList("GET_MY_INVOICES", null);
    }

    public List<Map<String, Object>> getMyInvoiceDetails(Long invoiceId) throws IOException {
        return new InvoiceController(socketClient).getInvoiceDetails(invoiceId);
    }

    public List<Map<String, Object>> getMyPayments() throws IOException {
        return socketClient.requestList("GET_MY_PAYMENTS", null);
    }
}
