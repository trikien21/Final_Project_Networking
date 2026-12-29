package client.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import client.network.SocketClient;

public class UtilityController {
    private final SocketClient socketClient;

    public UtilityController(SocketClient socketClient) {
        this.socketClient = socketClient;
    }

    // Đơn giá điện, nước.

    public String validateRate(String unit, String priceStr, String effectiveFromStr) {
        if (unit == null || unit.trim().isEmpty()) {
            return "Nhập đơn vị tính (kWh hoặc m³).";
        }
        try {
            BigDecimal price = new BigDecimal(priceStr.trim());
            if (price.compareTo(BigDecimal.ZERO) < 0) {
                return "Đơn giá không được âm.";
            }
        } catch (Exception e) {
            return "Đơn giá phải là số hợp lệ.";
        }
        try {
            LocalDate.parse(effectiveFromStr.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            return "Ngày áp dụng phải có dạng yyyy-MM-dd.";
        }
        return null;
    }

    public List<Map<String, Object>> getAllRates() throws IOException {
        return socketClient.requestList("GET_UTILITY_RATES", null);
    }

    public String addRate(Map<String, Object> data) throws IOException {
        socketClient.request("ADD_UTILITY_RATE", data);
        return "Đã thêm đơn giá.";
    }

    // Mỗi đồng hồ thuộc một phòng.

    public String validateMeter(String roomIdStr, String meterNo, String installedAtStr) {
        try {
            if (Long.parseLong(roomIdStr.trim()) <= 0) {
                return "ID phòng phải lớn hơn 0.";
            }
        } catch (Exception e) {
            return "ID phòng không hợp lệ.";
        }
        if (meterNo == null || meterNo.trim().isEmpty()) {
            return "Nhập số sê-ri đồng hồ.";
        }
        try {
            LocalDate.parse(installedAtStr.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            return "Ngày lắp đặt phải có dạng yyyy-MM-dd.";
        }
        return null;
    }

    public List<Map<String, Object>> getAllMeters() throws IOException {
        return socketClient.requestList("GET_UTILITY_METERS", null);
    }

    public String addMeter(Map<String, Object> data) throws IOException {
        socketClient.request("ADD_UTILITY_METER", data);
        return "Đã thêm đồng hồ.";
    }

    // Kiểm tra chỉ số trước khi gửi lên Server.

    public String validateReading(
            String meterIdStr, String contractIdStr, String rateIdStr,
            String billingMonthStr, String readingDateStr,
            String prevStr, String currStr, String unitPriceStr) {
        try {
            if (Long.parseLong(meterIdStr.trim()) <= 0)
                return "ID đồng hồ phải lớn hơn 0.";
            if (Long.parseLong(contractIdStr.trim()) <= 0)
                return "ID hợp đồng phải lớn hơn 0.";
            if (Long.parseLong(rateIdStr.trim()) <= 0)
                return "ID đơn giá phải lớn hơn 0.";
        } catch (Exception e) {
            return "ID đồng hồ, hợp đồng và đơn giá phải là số nguyên dương.";
        }
        try {
            LocalDate bm = LocalDate.parse(billingMonthStr.trim());
            if (bm.getDayOfMonth() != 1) {
                return "Kỳ hóa đơn phải là ngày đầu tháng, ví dụ 2026-12-01.";
            }
        } catch (DateTimeParseException | NullPointerException e) {
            return "Kỳ hóa đơn phải có dạng yyyy-MM-01.";
        }
        try {
            LocalDate.parse(readingDateStr.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            return "Ngày ghi chỉ số phải có dạng yyyy-MM-dd.";
        }
        try {
            BigDecimal prev = new BigDecimal(prevStr.trim());
            BigDecimal curr = new BigDecimal(currStr.trim());
            BigDecimal price = new BigDecimal(unitPriceStr.trim());
            if (prev.compareTo(BigDecimal.ZERO) < 0 || price.compareTo(BigDecimal.ZERO) < 0) {
                return "Chỉ số cũ và đơn giá không được âm.";
            }
            if (curr.compareTo(prev) < 0) {
                return "Chỉ số mới không được nhỏ hơn chỉ số cũ.";
            }
        } catch (Exception e) {
            return "Chỉ số cũ, chỉ số mới và đơn giá phải là số hợp lệ.";
        }
        return null;
    }

    public List<Map<String, Object>> getAllReadings() throws IOException {
        return socketClient.requestList("GET_UTILITY_READINGS", null);
    }

    public String recordReading(Map<String, Object> data) throws IOException {
        socketClient.request("RECORD_UTILITY_READING", data);
        return "Đã ghi chỉ số.";
    }
}
