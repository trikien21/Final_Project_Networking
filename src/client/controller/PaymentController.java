package client.controller;

import client.Vietnamese;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SessionManager;
import client.network.SocketClient;

public class PaymentController {
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final SocketClient socketClient;

    private static final List<Map<String, Object>> DEMO_PAYMENTS = new ArrayList<>();
    private static long demoNextId = 1;
    private static boolean demoInitialized = false;

    public PaymentController(SocketClient socketClient) {
        this.socketClient = socketClient;
        initDemoDataOnce();
    }

    private static synchronized void initDemoDataOnce() {
        if (demoInitialized) {
            return;
        }
        demoInitialized = true;
        // Khoi tao cung InvoiceController de khop so du 1.000.000 da tra cho
        // INV-202611-001
        InvoiceController.findDemoInvoiceById(1L);
        Map<String, Object> p1 = new LinkedHashMap<>();
        p1.put("paymentId", demoNextId++);
        p1.put("paymentCode", "PAY-202612-001");
        p1.put("invoiceId", 1L);
        p1.put("amount", new BigDecimal("1000000"));
        p1.put("paymentMethod", "BANK_TRANSFER");
        p1.put("transactionReference", "VCB99887766");
        p1.put("paymentDate", "2026-12-03 10:15:00");
        p1.put("status", "COMPLETED");
        p1.put("note", "Thanh toán đợt 1");
        DEMO_PAYMENTS.add(p1);
    }

    private boolean isDemoMode() {
        return "DEMO_TOKEN".equals(SessionManager.getInstance().getToken());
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

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllPayments() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(DEMO_PAYMENTS);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_ALL_PAYMENTS", getToken(), null);
        Vietnamese.checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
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
        if (isDemoMode()) {
            String code = String.valueOf(data.get("paymentCode"));
            for (Map<String, Object> p : DEMO_PAYMENTS) {
                if (code.equalsIgnoreCase(String.valueOf(p.get("paymentCode")))) {
                    throw new IOException("Mã giao dịch " + code + " đã tồn tại.");
                }
            }
            Long invoiceId = toLong(data.get("invoiceId"));
            Map<String, Object> inv = InvoiceController.findDemoInvoiceById(invoiceId);
            if (inv == null) {
                throw new IOException("Không tìm thấy hóa đơn số " + invoiceId);
            }
            if ("DRAFT".equals(inv.get("status"))) {
                throw new IOException("Hãy phát hành hóa đơn trước khi thu tiền.");
            }
            if ("CANCELLED".equals(inv.get("status"))) {
                throw new IOException("Hóa đơn đã bị hủy, không thể thanh toán.");
            }
            BigDecimal amount = InvoiceController.toBigDecimal(data.get("amount"));
            BigDecimal remaining = InvoiceController.toBigDecimal(inv.get("remainingAmount"));
            if (amount.compareTo(remaining) > 0) {
                throw new IOException("Số tiền thanh toán (" + amount + ") vượt quá số dư còn lại ("
                        + remaining + ").");
            }

            Map<String, Object> copy = new LinkedHashMap<>(data);
            copy.put("paymentId", demoNextId++);
            copy.put("paymentDate", LocalDateTime.now().format(DT_FMT));
            copy.put("status", "COMPLETED");
            DEMO_PAYMENTS.add(copy);

            BigDecimal newPaid = sumCompletedForInvoice(invoiceId);
            InvoiceController.updateDemoInvoicePayment(invoiceId, newPaid);
            return "Đã ghi nhận thanh toán. Trạng thái hóa đơn số " + invoiceId + ": " + Vietnamese.label(inv.get("status"))
                    + " (xem thử).";
        }
        Map<String, Object> res = socketClient.sendRequest("RECORD_PAYMENT", getToken(), data);
        Vietnamese.checkSuccess(res);
        return "Đã ghi nhận thanh toán.";
    }

    public String voidPayment(Long paymentId) throws IOException {
        if (isDemoMode()) {
            for (Map<String, Object> p : DEMO_PAYMENTS) {
                if (paymentId.equals(toLong(p.get("paymentId")))) {
                    if ("VOIDED".equals(p.get("status"))) {
                        throw new IOException("Giao dịch này đã bị hủy.");
                    }
                    p.put("status", "VOIDED");
                    Long invoiceId = toLong(p.get("invoiceId"));
                    BigDecimal newPaid = sumCompletedForInvoice(invoiceId);
                    InvoiceController.updateDemoInvoicePayment(invoiceId, newPaid);
                    return "Đã hủy giao dịch và cập nhật hóa đơn (xem thử).";
                }
            }
            throw new IOException("Không tìm thấy giao dịch thanh toán.");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("paymentId", paymentId);
        Map<String, Object> res = socketClient.sendRequest("VOID_PAYMENT", getToken(), payload);
        Vietnamese.checkSuccess(res);
        return "Đã hủy giao dịch thanh toán.";
    }

    private BigDecimal sumCompletedForInvoice(Long invoiceId) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Map<String, Object> p : DEMO_PAYMENTS) {
            if (invoiceId.equals(toLong(p.get("invoiceId"))) && "COMPLETED".equals(p.get("status"))) {
                sum = sum.add(InvoiceController.toBigDecimal(p.get("amount")));
            }
        }
        return sum;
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
