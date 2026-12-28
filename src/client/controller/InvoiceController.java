package client.controller;

import client.Vietnamese;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SessionManager;
import client.network.SocketClient;
import common.model.Contract;
import common.model.UtilityMeter;
import common.model.UtilityReading;
import common.protocol.JsonUtil;

public class InvoiceController {
    private final SocketClient socketClient;

    // Dung chung danh sach Demo de PaymentController cap nhat so du / trang thai hoa don
    private static final List<Map<String, Object>> DEMO_INVOICES = new ArrayList<>();
    private static long demoNextId = 1;
    private static boolean demoInitialized = false;

    public InvoiceController(SocketClient socketClient) {
        this.socketClient = socketClient;
        initDemoDataOnce();
    }

    // Lấy tiền phòng và từng đồng hồ của đúng hợp đồng, đúng kỳ.
    public record Charges(List<Map<String, Object>> items, LocalDate dueDate) {}

    public Charges loadCharges(long contractId, String month) throws IOException {
        Map<String, Object> result = socketClient.sendRequest("GET_CONTRACT_BY_ID",
                getToken(), Map.of("contractId", contractId));
        Vietnamese.checkSuccess(result);
        Contract contract = JsonUtil.convertValue(result.get("data"), Contract.class);
        List<Map<String, Object>> items = new ArrayList<>();
        items.add(makeDetail("RENT", "Tiền phòng " + month, "1", "tháng",
                contract.getMonthlyRent().toPlainString()));

        UtilityController utility = new UtilityController(socketClient);
        List<UtilityMeter> meters = JsonUtil.convertList(utility.getAllMeters(), UtilityMeter.class);
        List<UtilityReading> readings = JsonUtil.convertList(utility.getAllReadings(), UtilityReading.class);
        for (UtilityReading reading : readings) {
            if (reading.getContractId() != contractId || !month.equals(reading.getBillingMonth().toString())) {
                continue;
            }
            if (reading.getConsumption().signum() == 0) continue;
            for (UtilityMeter meter : meters) {
                if (!meter.getMeterId().equals(reading.getMeterId())) continue;
                if (!meter.getRoomId().equals(contract.getRoomId())) {
                    throw new IOException("Đồng hồ không thuộc phòng trong hợp đồng.");
                }
                String type = meter.getUtilityType().name();
                boolean electricity = "ELECTRICITY".equals(type);
                Map<String, Object> item = makeDetail(type,
                        (electricity ? "Điện " : "Nước ") + meter.getMeterNumber(),
                        reading.getConsumption().toPlainString(), electricity ? "kWh" : "m³",
                        reading.getUnitPrice().toPlainString());
                item.put("readingId", reading.getReadingId());
                items.add(item);
            }
        }
        LocalDate dueDate = LocalDate.parse(month).plusMonths(1).withDayOfMonth(contract.getPaymentDueDay());
        return new Charges(items, dueDate);
    }

    private static synchronized void initDemoDataOnce() {
        if (demoInitialized) {
            return;
        }
        demoInitialized = true;

        List<Map<String, Object>> d1 = new ArrayList<>();
        d1.add(makeDetail("RENT", "Tiền phòng tháng 11/2026", "1", "tháng", "3000000"));
        d1.add(makeDetail("ELECTRICITY", "Tiền điện (85,5 kWh)", "85.5", "kWh", "3500"));
        d1.add(makeDetail("WATER", "Tiền nước (8 m³)", "8", "m3", "18000"));
        d1.add(makeDetail("SERVICE", "Rác và Internet", "1", "tháng", "150000"));
        DEMO_INVOICES.add(createDemoInvoice(
                "INV-202611-001", 1L, "2026-11-01", "2026-12-01", "2026-12-05",
                "ISSUED", "Hóa đơn tháng 11", d1, new BigDecimal("1000000")));

        List<Map<String, Object>> d2 = new ArrayList<>();
        d2.add(makeDetail("RENT", "Tiền phòng tháng 12/2026", "1", "tháng", "3000000"));
        d2.add(makeDetail("SERVICE", "Rác và Internet", "1", "tháng", "150000"));
        DEMO_INVOICES.add(createDemoInvoice(
                "INV-202612-001", 1L, "2026-12-01", "2026-12-28", "2027-01-05",
                "DRAFT", "Hóa đơn nháp tháng 12", d2, BigDecimal.ZERO));
    }

    public static Map<String, Object> makeDetail(
            String itemType, String description, String qtyStr, String unit, String unitPriceStr) {
        BigDecimal qty = new BigDecimal(qtyStr);
        BigDecimal price = new BigDecimal(unitPriceStr);
        BigDecimal lineTotal = qty.multiply(price).setScale(2, RoundingMode.HALF_UP);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("itemType", itemType);
        detail.put("description", description);
        detail.put("quantity", qty);
        detail.put("unit", unit);
        detail.put("unitPrice", price);
        detail.put("lineTotal", lineTotal);
        return detail;
    }

    private static Map<String, Object> createDemoInvoice(
            String code, Long contractId, String billingMonth, String issuedDate, String dueDate,
            String status, String notes, List<Map<String, Object>> details, BigDecimal paidAmount) {
        BigDecimal total = BigDecimal.ZERO;
        for (Map<String, Object> d : details) {
            total = total.add(toBigDecimal(d.get("lineTotal")));
        }
        BigDecimal remaining = total.subtract(paidAmount);
        String finalStatus = status;
        if ("ISSUED".equals(status) && paidAmount.compareTo(BigDecimal.ZERO) > 0) {
            finalStatus = remaining.compareTo(BigDecimal.ZERO) <= 0 ? "PAID" : "PARTIALLY_PAID";
        }

        Map<String, Object> inv = new LinkedHashMap<>();
        inv.put("invoiceId", demoNextId++);
        inv.put("invoiceCode", code);
        inv.put("contractId", contractId);
        inv.put("billingMonth", billingMonth);
        inv.put("issuedDate", issuedDate);
        inv.put("dueDate", dueDate);
        inv.put("totalAmount", total);
        inv.put("paidAmount", paidAmount);
        inv.put("remainingAmount", remaining);
        inv.put("status", finalStatus);
        inv.put("notes", notes);
        inv.put("details", details);
        return inv;
    }

    public static synchronized Map<String, Object> findDemoInvoiceById(Long invoiceId) {
        initDemoDataOnce();
        for (Map<String, Object> inv : DEMO_INVOICES) {
            if (invoiceId.equals(toLong(inv.get("invoiceId")))) {
                return inv;
            }
        }
        return null;
    }

    public static synchronized void updateDemoInvoicePayment(Long invoiceId, BigDecimal totalCompletedPaid) {
        Map<String, Object> inv = findDemoInvoiceById(invoiceId);
        if (inv == null) {
            return;
        }
        BigDecimal total = toBigDecimal(inv.get("totalAmount"));
        BigDecimal remaining = total.subtract(totalCompletedPaid);
        inv.put("paidAmount", totalCompletedPaid);
        inv.put("remainingAmount", remaining);

        String currentStatus = String.valueOf(inv.get("status"));
        if (!"CANCELLED".equals(currentStatus)) {
            if (totalCompletedPaid.compareTo(BigDecimal.ZERO) <= 0) {
                inv.put("status", "ISSUED");
            } else if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                inv.put("status", "PAID");
            } else {
                inv.put("status", "PARTIALLY_PAID");
            }
        }
    }

    private boolean isDemoMode() {
        return "DEMO_TOKEN".equals(SessionManager.getInstance().getToken());
    }

    public String validate(
            String invoiceCode, String contractIdStr, String billingMonthStr,
            String issuedDateStr, String dueDateStr,
            String rentStr, String elecStr, String waterStr, String serviceStr) {
        if (invoiceCode == null || invoiceCode.trim().isEmpty()) {
            return "Nhập mã hóa đơn, ví dụ INV-202612-002.";
        }
        try {
            if (Long.parseLong(contractIdStr.trim()) <= 0) {
                return "ID hợp đồng phải là số nguyên dương.";
            }
        } catch (Exception e) {
            return "ID hợp đồng không hợp lệ.";
        }
        try {
            LocalDate bm = LocalDate.parse(billingMonthStr.trim());
            if (bm.getDayOfMonth() != 1) {
                return "Kỳ hóa đơn phải là ngày đầu tháng (yyyy-MM-01).";
            }
        } catch (DateTimeParseException | NullPointerException e) {
            return "Kỳ hóa đơn phải có dạng yyyy-MM-01.";
        }

        LocalDate issuedDate = null;
        if (issuedDateStr != null && !issuedDateStr.trim().isEmpty()) {
            try {
                issuedDate = LocalDate.parse(issuedDateStr.trim());
            } catch (DateTimeParseException e) {
                return "Ngày phát hành phải có dạng yyyy-MM-dd.";
            }
        }
        LocalDate dueDate;
        try {
            dueDate = LocalDate.parse(dueDateStr.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            return "Hạn thanh toán phải có dạng yyyy-MM-dd.";
        }
        if (issuedDate != null && dueDate.isBefore(issuedDate)) {
            return "Hạn thanh toán không được trước ngày phát hành.";
        }

        BigDecimal total = BigDecimal.ZERO;
        String[] amounts = {rentStr, elecStr, waterStr, serviceStr};
        for (String s : amounts) {
            if (s != null && !s.trim().isEmpty()) {
                try {
                    BigDecimal val = new BigDecimal(s.trim());
                    if (val.compareTo(BigDecimal.ZERO) < 0) {
                        return "Các khoản tiền không được âm.";
                    }
                    total = total.add(val);
                } catch (NumberFormatException e) {
                    return "Các khoản tiền phải là số hợp lệ.";
                }
            }
        }
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            return "Hóa đơn phải có ít nhất một khoản thu lớn hơn 0.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllInvoices() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(DEMO_INVOICES);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_ALL_INVOICES", getToken(), null);
        Vietnamese.checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    public List<Map<String, Object>> searchInvoices(String keyword, String status) throws IOException {
        List<Map<String, Object>> all = getAllInvoices();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        String st = (status == null || "TAT CA".equals(status)) ? "" : status;

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> inv : all) {
            String code = String.valueOf(inv.getOrDefault("invoiceCode", "")).toLowerCase();
            String contractId = String.valueOf(inv.getOrDefault("contractId", "")).toLowerCase();
            String month = String.valueOf(inv.getOrDefault("billingMonth", "")).toLowerCase();
            String invStatus = String.valueOf(inv.getOrDefault("status", ""));

            boolean matchKw = kw.isEmpty() || code.contains(kw) || contractId.contains(kw) || month.contains(kw);
            boolean matchSt = st.isEmpty() || st.equals(invStatus);
            if (matchKw && matchSt) {
                result.add(inv);
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getInvoiceDetails(Long invoiceId) throws IOException {
        if (isDemoMode()) {
            Map<String, Object> inv = findDemoInvoiceById(invoiceId);
            if (inv != null && inv.get("details") instanceof List) {
                return (List<Map<String, Object>>) inv.get("details");
            }
            return new ArrayList<>();
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("invoiceId", invoiceId);
        Map<String, Object> res = socketClient.sendRequest("GET_INVOICE_DETAIL", getToken(), payload);
        Vietnamese.checkSuccess(res);
        Object data = res.get("data");
        if (data instanceof Map) {
            Object details = ((Map<String, Object>) data).get("details");
            if (details instanceof List) {
                return (List<Map<String, Object>>) details;
            }
        } else if (data instanceof List) {
            return (List<Map<String, Object>>) data;
        }
        return new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public String createInvoice(Map<String, Object> data) throws IOException {
        if (isDemoMode()) {
            String code = String.valueOf(data.get("invoiceCode"));
            String contractId = String.valueOf(data.get("contractId"));
            String billingMonth = String.valueOf(data.get("billingMonth"));
            for (Map<String, Object> inv : DEMO_INVOICES) {
                if (code.equalsIgnoreCase(String.valueOf(inv.get("invoiceCode")))) {
                    throw new IOException("Mã hóa đơn " + code + " đã tồn tại.");
                }
                if (contractId.equals(String.valueOf(inv.get("contractId")))
                        && billingMonth.equals(String.valueOf(inv.get("billingMonth")))) {
                    throw new IOException("Hợp đồng này đã có hóa đơn trong kỳ " + billingMonth + ".");
                }
            }
            List<Map<String, Object>> details = (List<Map<String, Object>>) data.get("details");
            Map<String, Object> created = createDemoInvoice(
                    code,
                    toLong(data.get("contractId")),
                    billingMonth,
                    data.get("issuedDate") != null ? String.valueOf(data.get("issuedDate")) : null,
                    String.valueOf(data.get("dueDate")),
                    String.valueOf(data.getOrDefault("status", "DRAFT")),
                    String.valueOf(data.getOrDefault("notes", "")),
                    details,
                    BigDecimal.ZERO
            );
            DEMO_INVOICES.add(created);
            return "Đã lập hóa đơn. Tổng tiền: " + created.get("totalAmount") + " (xem thử).";
        }
        Map<String, Object> res = socketClient.sendRequest("CREATE_INVOICE", getToken(), data);
        Vietnamese.checkSuccess(res);
        return "Đã lưu nháp. Chọn hóa đơn trong bảng và bấm Phát hành khi đã kiểm tra xong.";
    }

    public String changeInvoiceStatus(Long invoiceId, String action, String targetStatus, String dueDate) throws IOException {
        if ("ISSUED".equals(targetStatus)) {
            try {
                if (LocalDate.parse(dueDate).isBefore(LocalDate.now())) {
                    throw new IOException("Hạn thanh toán đã qua. Hãy sửa hạn trước khi phát hành.");
                }
            } catch (DateTimeParseException e) {
                throw new IOException("Hạn thanh toán phải có dạng yyyy-MM-dd.");
            }
        }
        if (isDemoMode()) {
            Map<String, Object> inv = findDemoInvoiceById(invoiceId);
            if (inv == null) {
                throw new IOException("Không tìm thấy hóa đơn.");
            }
            if ("CANCELLED".equals(targetStatus) && toBigDecimal(inv.get("paidAmount")).compareTo(BigDecimal.ZERO) > 0) {
                throw new IOException("Không thể hủy hóa đơn đã có thanh toán.");
            }
            if ("ISSUED".equals(targetStatus)) {
                if (!"DRAFT".equals(inv.get("status"))) throw new IOException("Chỉ có thể phát hành hóa đơn nháp.");
                inv.put("issuedDate", LocalDate.now().toString());
                inv.put("dueDate", dueDate);
            }
            inv.put("status", targetStatus);
            return "Trạng thái hóa đơn mới: " + Vietnamese.label(targetStatus) + " (xem thử).";
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("invoiceId", invoiceId);
        if ("ISSUED".equals(targetStatus)) payload.put("dueDate", dueDate);
        Map<String, Object> res = socketClient.sendRequest(action, getToken(), payload);
        Vietnamese.checkSuccess(res);
        return "Đã cập nhật trạng thái hóa đơn.";
    }

    private String getToken() {
        return SessionManager.getInstance().getToken();
    }

    private static Long toLong(Object val) {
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

    public static BigDecimal toBigDecimal(Object val) {
        if (val instanceof BigDecimal) {
            return (BigDecimal) val;
        }
        if (val != null) {
            try {
                return new BigDecimal(String.valueOf(val));
            } catch (NumberFormatException ignored) {
            }
        }
        return BigDecimal.ZERO;
    }
}
