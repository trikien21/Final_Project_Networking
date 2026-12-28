package client.controller;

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
        p1.put("note", "Thanh toan dot 1");
        DEMO_PAYMENTS.add(p1);
    }

    private boolean isDemoMode() {
        return "DEMO_TOKEN".equals(SessionManager.getInstance().getToken());
    }

    public String validate(String paymentCode, String invoiceIdStr, String amountStr) {
        if (paymentCode == null || paymentCode.trim().isEmpty()) {
            return "Vui long nhap ma giao dich (vi du: PAY-202612-002).";
        }
        try {
            if (Long.parseLong(invoiceIdStr.trim()) <= 0) {
                return "ID hoa don phai la so nguyen duong.";
            }
        } catch (Exception e) {
            return "ID hoa don khong hop le.";
        }
        try {
            BigDecimal amount = new BigDecimal(amountStr.trim());
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                return "So tien thanh toan phai lon hon 0.";
            }
        } catch (Exception e) {
            return "So tien thanh toan phai la so hop le.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllPayments() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(DEMO_PAYMENTS);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_ALL_PAYMENTS", getToken(), null);
        checkSuccess(res);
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
                    throw new IOException("Ma giao dich " + code + " da ton tai.");
                }
            }
            Long invoiceId = toLong(data.get("invoiceId"));
            Map<String, Object> inv = InvoiceController.findDemoInvoiceById(invoiceId);
            if (inv == null) {
                throw new IOException("Khong tim thay hoa don ID = " + invoiceId);
            }
            if ("CANCELLED".equals(inv.get("status"))) {
                throw new IOException("Hoa don da bi huy, khong the thanh toan.");
            }
            BigDecimal amount = InvoiceController.toBigDecimal(data.get("amount"));
            BigDecimal remaining = InvoiceController.toBigDecimal(inv.get("remainingAmount"));
            if (amount.compareTo(remaining) > 0) {
                throw new IOException("So tien thanh toan (" + amount + ") vuot qua so du con lai ("
                        + remaining + ") (DB-09).");
            }

            Map<String, Object> copy = new LinkedHashMap<>(data);
            copy.put("paymentId", demoNextId++);
            copy.put("paymentDate", LocalDateTime.now().format(DT_FMT));
            copy.put("status", "COMPLETED");
            DEMO_PAYMENTS.add(copy);

            BigDecimal newPaid = sumCompletedForInvoice(invoiceId);
            InvoiceController.updateDemoInvoicePayment(invoiceId, newPaid);
            return "Ghi nhan thanh toan thanh cong! Trang thai HD #" + invoiceId + ": " + inv.get("status")
                    + " (Demo).";
        }
        Map<String, Object> res = socketClient.sendRequest("RECORD_PAYMENT", getToken(), data);
        checkSuccess(res);
        return getMessage(res, "Ghi nhan thanh toan thanh cong.");
    }

    public String voidPayment(Long paymentId) throws IOException {
        if (isDemoMode()) {
            for (Map<String, Object> p : DEMO_PAYMENTS) {
                if (paymentId.equals(toLong(p.get("paymentId")))) {
                    if ("VOIDED".equals(p.get("status"))) {
                        throw new IOException("Giao dich nay da bi huy truoc do.");
                    }
                    p.put("status", "VOIDED");
                    Long invoiceId = toLong(p.get("invoiceId"));
                    BigDecimal newPaid = sumCompletedForInvoice(invoiceId);
                    InvoiceController.updateDemoInvoicePayment(invoiceId, newPaid);
                    return "Da huy giao dich (VOIDED) va tinh lai trang thai hoa don (Demo).";
                }
            }
            throw new IOException("Khong tim thay giao dich thanh toan.");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("paymentId", paymentId);
        Map<String, Object> res = socketClient.sendRequest("VOID_PAYMENT", getToken(), payload);
        checkSuccess(res);
        return getMessage(res, "Huy giao dich thanh toan thanh cong.");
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