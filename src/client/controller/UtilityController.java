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

import client.network.SessionManager;
import client.network.SocketClient;

public class UtilityController {
    private final SocketClient socketClient;

    private final List<Map<String, Object>> demoRates = new ArrayList<>();
    private final List<Map<String, Object>> demoMeters = new ArrayList<>();
    private final List<Map<String, Object>> demoReadings = new ArrayList<>();
    private long nextRateId = 1;
    private long nextMeterId = 1;
    private long nextReadingId = 1;

    public UtilityController(SocketClient socketClient) {
        this.socketClient = socketClient;
        initDemoData();
    }

    private void initDemoData() {
        demoRates.add(createDemoRate("ELECTRICITY", "kWh", "3500", "2026-01-01"));
        demoRates.add(createDemoRate("WATER", "m3", "18000", "2026-01-01"));

        demoMeters.add(createDemoMeter(1L, "ELECTRICITY", "EL-P101-01", "2025-12-01", "ACTIVE"));
        demoMeters.add(createDemoMeter(1L, "WATER", "WT-P101-01", "2025-12-01", "ACTIVE"));

        demoReadings.add(createDemoReading(1L, 1L, 1L, "2026-11-01", "2026-11-30", "120.0", "205.5", "3500"));
        demoReadings.add(createDemoReading(2L, 1L, 2L, "2026-11-01", "2026-11-30", "30.0", "38.0", "18000"));
    }

    private Map<String, Object> createDemoRate(String type, String unit, String price, String effectiveFrom) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rateId", nextRateId++);
        m.put("utilityType", type);
        m.put("unit", unit);
        m.put("pricePerUnit", new BigDecimal(price));
        m.put("effectiveFrom", effectiveFrom);
        return m;
    }

    private Map<String, Object> createDemoMeter(Long roomId, String type, String meterNo, String installedAt,
            String status) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("meterId", nextMeterId++);
        m.put("roomId", roomId);
        m.put("utilityType", type);
        m.put("meterNumber", meterNo);
        m.put("installedAt", installedAt);
        m.put("status", status);
        return m;
    }

    private Map<String, Object> createDemoReading(
            Long meterId, Long contractId, Long rateId,
            String billingMonth, String readingDate,
            String prevStr, String currStr, String unitPriceStr) {
        BigDecimal prev = new BigDecimal(prevStr);
        BigDecimal curr = new BigDecimal(currStr);
        BigDecimal unitPrice = new BigDecimal(unitPriceStr);
        BigDecimal consumption = curr.subtract(prev);
        BigDecimal amount = consumption.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("readingId", nextReadingId++);
        m.put("meterId", meterId);
        m.put("contractId", contractId);
        m.put("rateId", rateId);
        m.put("billingMonth", billingMonth);
        m.put("readingDate", readingDate);
        m.put("previousReading", prev);
        m.put("currentReading", curr);
        m.put("consumption", consumption);
        m.put("unitPrice", unitPrice);
        m.put("amount", amount);
        return m;
    }

    private boolean isDemoMode() {
        return "DEMO_TOKEN".equals(SessionManager.getInstance().getToken());
    }

    // --- 1. DON GIA (utility_rates) ---

    public String validateRate(String unit, String priceStr, String effectiveFromStr) {
        if (unit == null || unit.trim().isEmpty()) {
            return "Vui long nhap don vi tinh (kWh hoac m3).";
        }
        try {
            BigDecimal price = new BigDecimal(priceStr.trim());
            if (price.compareTo(BigDecimal.ZERO) < 0) {
                return "Don gia khong duoc am.";
            }
        } catch (Exception e) {
            return "Don gia phai la so hop le.";
        }
        try {
            LocalDate.parse(effectiveFromStr.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            return "Ngay ap dung phai dung dinh dang yyyy-MM-dd.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllRates() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(demoRates);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_UTILITY_RATES", getToken(), null);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    public String addRate(Map<String, Object> data) throws IOException {
        if (isDemoMode()) {
            for (Map<String, Object> r : demoRates) {
                if (String.valueOf(r.get("utilityType")).equals(data.get("utilityType"))
                        && String.valueOf(r.get("effectiveFrom")).equals(data.get("effectiveFrom"))) {
                    throw new IOException("Da ton tai don gia cho loai dich vu va ngay ap dung nay.");
                }
            }
            Map<String, Object> copy = new LinkedHashMap<>(data);
            copy.put("rateId", nextRateId++);
            demoRates.add(copy);
            return "Them don gia thanh cong (Demo).";
        }
        Map<String, Object> res = socketClient.sendRequest("ADD_UTILITY_RATE", getToken(), data);
        checkSuccess(res);
        return getMessage(res, "Them don gia thanh cong.");
    }

    // --- 2. DONG HO (utility_meters) ---

    public String validateMeter(String roomIdStr, String meterNo, String installedAtStr) {
        try {
            if (Long.parseLong(roomIdStr.trim()) <= 0) {
                return "ID phong phai lon hon 0.";
            }
        } catch (Exception e) {
            return "ID phong khong hop le.";
        }
        if (meterNo == null || meterNo.trim().isEmpty()) {
            return "Vui long nhap so seri dong ho.";
        }
        try {
            LocalDate.parse(installedAtStr.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            return "Ngay lap dat phai dung dinh dang yyyy-MM-dd.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllMeters() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(demoMeters);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_UTILITY_METERS", getToken(), null);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    public String addMeter(Map<String, Object> data) throws IOException {
        if (isDemoMode()) {
            String no = String.valueOf(data.get("meterNumber"));
            for (Map<String, Object> m : demoMeters) {
                if (no.equalsIgnoreCase(String.valueOf(m.get("meterNumber")))) {
                    throw new IOException("So seri dong ho " + no + " da ton tai.");
                }
            }
            Map<String, Object> copy = new LinkedHashMap<>(data);
            copy.put("meterId", nextMeterId++);
            demoMeters.add(copy);
            return "Them dong ho thanh cong (Demo).";
        }
        Map<String, Object> res = socketClient.sendRequest("ADD_UTILITY_METER", getToken(), data);
        checkSuccess(res);
        return getMessage(res, "Them dong ho thanh cong.");
    }

    // --- 3. GHI CHI SO (utility_readings) ---

    public String validateReading(
            String meterIdStr, String contractIdStr, String rateIdStr,
            String billingMonthStr, String readingDateStr,
            String prevStr, String currStr, String unitPriceStr) {
        try {
            if (Long.parseLong(meterIdStr.trim()) <= 0)
                return "ID dong ho phai > 0.";
            if (Long.parseLong(contractIdStr.trim()) <= 0)
                return "ID hop dong phai > 0.";
            if (Long.parseLong(rateIdStr.trim()) <= 0)
                return "ID don gia phai > 0.";
        } catch (Exception e) {
            return "ID dong ho, hop dong va don gia phai la so nguyen duong.";
        }
        try {
            LocalDate bm = LocalDate.parse(billingMonthStr.trim());
            if (bm.getDayOfMonth() != 1) {
                return "Ky hoa don (billing_month) phai la ngay dau thang, vi du: 2026-12-01.";
            }
        } catch (DateTimeParseException | NullPointerException e) {
            return "Ky hoa don phai dung dinh dang yyyy-MM-01.";
        }
        try {
            LocalDate.parse(readingDateStr.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            return "Ngay ghi chi so phai dung dinh dang yyyy-MM-dd.";
        }
        try {
            BigDecimal prev = new BigDecimal(prevStr.trim());
            BigDecimal curr = new BigDecimal(currStr.trim());
            BigDecimal price = new BigDecimal(unitPriceStr.trim());
            if (prev.compareTo(BigDecimal.ZERO) < 0 || price.compareTo(BigDecimal.ZERO) < 0) {
                return "Chi so cu va don gia khong duoc am.";
            }
            if (curr.compareTo(prev) < 0) {
                return "Chi so moi khong duoc nho hon chi so cu (DB-04).";
            }
        } catch (Exception e) {
            return "Chi so cu, chi so moi va don gia phai la so hop le.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllReadings() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(demoReadings);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_UTILITY_READINGS", getToken(), null);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    public String recordReading(Map<String, Object> data) throws IOException {
        if (isDemoMode()) {
            String meterId = String.valueOf(data.get("meterId"));
            String billingMonth = String.valueOf(data.get("billingMonth"));
            for (Map<String, Object> r : demoReadings) {
                if (meterId.equals(String.valueOf(r.get("meterId")))
                        && billingMonth.equals(String.valueOf(r.get("billingMonth")))) {
                    throw new IOException("Dong ho nay da duoc ghi chi so cho ky " + billingMonth + " (DB-05).");
                }
            }
            BigDecimal prev = new BigDecimal(String.valueOf(data.get("previousReading")));
            BigDecimal curr = new BigDecimal(String.valueOf(data.get("currentReading")));
            BigDecimal price = new BigDecimal(String.valueOf(data.get("unitPrice")));
            BigDecimal consumption = curr.subtract(prev);
            BigDecimal amount = consumption.multiply(price).setScale(2, RoundingMode.HALF_UP);

            Map<String, Object> copy = new LinkedHashMap<>(data);
            copy.put("readingId", nextReadingId++);
            copy.put("consumption", consumption);
            copy.put("amount", amount);
            demoReadings.add(copy);
            return "Ghi chi so thanh cong! Thanh tien: " + amount + " (Demo).";
        }
        Map<String, Object> res = socketClient.sendRequest("RECORD_UTILITY_READING", getToken(), data);
        checkSuccess(res);
        return getMessage(res, "Ghi chi so thanh cong.");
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
}