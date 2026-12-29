package client.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SocketClient;
import common.model.Contract;
import common.model.UtilityMeter;
import common.model.UtilityReading;
import common.protocol.JsonUtil;

public class InvoiceController {
    private final SocketClient socketClient;

    public InvoiceController(SocketClient socketClient) {
        this.socketClient = socketClient;
    }

    // Lấy tiền phòng và từng đồng hồ của đúng hợp đồng, đúng kỳ.
    public record Charges(List<Map<String, Object>> items, LocalDate dueDate) {}

    public Charges loadCharges(long contractId, String month) throws IOException {
        Object result = socketClient.request("GET_CONTRACT_BY_ID", Map.of("contractId", contractId));
        Contract contract = JsonUtil.convertValue(result, Contract.class);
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

    public List<Map<String, Object>> getAllInvoices() throws IOException {
        return socketClient.requestList("GET_ALL_INVOICES", null);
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
        Map<String, Object> invoice = socketClient.requestMap("GET_INVOICE_DETAIL", Map.of("invoiceId", invoiceId));
        Object details = invoice.get("details");
        return details instanceof List ? (List<Map<String, Object>>) details : List.of();
    }

    public String createInvoice(Map<String, Object> data) throws IOException {
        socketClient.request("CREATE_INVOICE", data);
        return "Đã lưu nháp. Chọn hóa đơn trong bảng và bấm Phát hành khi đã kiểm tra xong.";
    }

    public String changeInvoiceStatus(Long invoiceId, String action, String dueDate) throws IOException {
        if ("ISSUE_INVOICE".equals(action)) {
            try {
                if (LocalDate.parse(dueDate).isBefore(LocalDate.now())) {
                    throw new IOException("Hạn thanh toán đã qua. Hãy sửa hạn trước khi phát hành.");
                }
            } catch (DateTimeParseException e) {
                throw new IOException("Hạn thanh toán phải có dạng yyyy-MM-dd.");
            }
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("invoiceId", invoiceId);
        if ("ISSUE_INVOICE".equals(action)) payload.put("dueDate", dueDate);
        socketClient.request(action, payload);
        return "Đã cập nhật trạng thái hóa đơn.";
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
