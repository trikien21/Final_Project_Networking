package client.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import client.network.SocketClient;

public class PaymentController {
    private final SocketClient socketClient;

    public PaymentController(SocketClient socketClient) {
        this.socketClient = socketClient;
    }

    public String validate(String paymentCode, String invoiceIdStr, String amountStr) {
        if (paymentCode == null || paymentCode.trim().isEmpty()) {
            return "Nhập mã giao dịch, ví dụ PAY-202612-002.";
        }
        try {
            if (Long.parseLong(invoiceIdStr.trim()) <= 0) {
                return "ID hóa đơn phải là số nguyên dương.";
            }
        } catch (Exception e) {
            return "ID hóa đơn không hợp lệ.";
        }
        try {
            BigDecimal amount = new BigDecimal(amountStr.trim());
            if (amount.stripTrailingZeros().scale() > 2) {
                return "Số tiền thu chỉ được có tối đa 2 chữ số thập phân.";
            }
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                return "Số tiền thanh toán phải lớn hơn 0.";
            }
        } catch (Exception e) {
            return "Số tiền thanh toán phải là số hợp lệ.";
        }
        return null;
    }

    public List<Map<String, Object>> getAllPayments() throws IOException {
        return socketClient.requestList("GET_ALL_PAYMENTS", null);
    }

    public List<Map<String, Object>> searchPayments(String keyword, String status) throws IOException {
        List<Map<String, Object>> all = getAllPayments();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        String st = (status == null || "TAT CA".equals(status)) ? "" : status;

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> p : all) {
            String code = String.valueOf(p.getOrDefault("paymentCode", "")).toLowerCase();
            String invId = String.valueOf(p.getOrDefault("invoiceId", "")).toLowerCase();
            String ref = String.valueOf(p.getOrDefault("transactionReference", "")).toLowerCase();
            String pStatus = String.valueOf(p.getOrDefault("status", ""));

            boolean matchKw = kw.isEmpty() || code.contains(kw) || invId.contains(kw) || ref.contains(kw);
            boolean matchSt = st.isEmpty() || st.equals(pStatus);
            if (matchKw && matchSt) {
                result.add(p);
            }
        }
        return result;
    }

    public String recordPayment(Map<String, Object> data) throws IOException {
        socketClient.request("RECORD_PAYMENT", data);
        return "Đã ghi nhận thanh toán.";
    }

    public String voidPayment(Long paymentId) throws IOException {
        socketClient.request("VOID_PAYMENT", Map.of("paymentId", paymentId));
        return "Đã hủy giao dịch thanh toán.";
    }
}
