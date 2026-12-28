package server.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import server.exception.ServerException;

public final class PayloadUtil {
    private static final DateTimeFormatter SPACE_DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private PayloadUtil() {
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> asMap(Object data) {
        if (data == null) {
            return Collections.emptyMap();
        }
        if (data instanceof Map) {
            return (Map<String, Object>) data;
        }
        throw ServerException.badRequest("Du lieu gui len phai la doi tuong JSON.");
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> asRequiredMap(Object data) {
        if (!(data instanceof Map)) {
            throw ServerException.badRequest("Thieu du lieu dau vao (yeu cau doi tuong JSON).");
        }
        return (Map<String, Object>) data;
    }

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> getMapList(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val == null) {
            return Collections.emptyList();
        }
        if (!(val instanceof List)) {
            throw ServerException.validation("Truong '" + key + "' phai la danh sach.");
        }
        return (List<Map<String, Object>>) val;
    }

    public static String getString(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val == null) {
            return null;
        }
        String s = String.valueOf(val).trim();
        return s.isEmpty() ? null : s;
    }

    public static String getRawString(Map<String, Object> map, String key) {
        Object val = map.get(key);
        return val == null ? null : String.valueOf(val);
    }

    public static String getRequiredString(Map<String, Object> map, String key, String label) {
        String s = getString(map, key);
        if (s == null) {
            throw ServerException.validation("Vui long nhap " + label + ".");
        }
        return s;
    }

    public static Long getLong(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val == null) {
            return null;
        }
        if (val instanceof Number) {
            return ((Number) val).longValue();
        }
        String s = String.valueOf(val).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            throw ServerException.validation("Truong '" + key + "' phai la so nguyen hop le.");
        }
    }

    public static Long getRequiredLong(Map<String, Object> map, String key, String label) {
        Long val = getLong(map, key);
        if (val == null || val <= 0) {
            throw ServerException.validation(label + " phai la so nguyen duong.");
        }
        return val;
    }

    public static Integer getInteger(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val == null) {
            return null;
        }
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        String s = String.valueOf(val).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw ServerException.validation("Truong '" + key + "' phai la so nguyen hop le.");
        }
    }

    public static BigDecimal getBigDecimal(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val == null) {
            return null;
        }
        if (val instanceof BigDecimal) {
            return (BigDecimal) val;
        }
        String s = String.valueOf(val).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            throw ServerException.validation("Truong '" + key + "' phai la so hop le.");
        }
    }

    public static BigDecimal getRequiredBigDecimal(Map<String, Object> map, String key, String label) {
        BigDecimal val = getBigDecimal(map, key);
        if (val == null) {
            throw ServerException.validation("Vui long nhap " + label + ".");
        }
        return val;
    }

    public static LocalDate getLocalDate(Map<String, Object> map, String key) {
        String s = getString(map, key);
        if (s == null) {
            return null;
        }
        try {
            return LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            throw ServerException.validation("Truong '" + key + "' phai dung dinh dang yyyy-MM-dd.");
        }
    }

    public static LocalDate getRequiredLocalDate(Map<String, Object> map, String key, String label) {
        LocalDate d = getLocalDate(map, key);
        if (d == null) {
            throw ServerException.validation("Vui long nhap " + label + " (yyyy-MM-dd).");
        }
        return d;
    }

    public static LocalDateTime getLocalDateTime(Map<String, Object> map, String key) {
        String s = getString(map, key);
        if (s == null) {
            return null;
        }
        try {
            if (s.contains("T")) {
                return LocalDateTime.parse(s);
            }
            return LocalDateTime.parse(s, SPACE_DT);
        } catch (DateTimeParseException e) {
            throw ServerException.validation("Truong '" + key + "' khong dung dinh dang ngay gio.");
        }
    }

    public static <E extends Enum<E>> E getEnum(Map<String, Object> map, String key, Class<E> enumClass, E defaultValue) {
        String s = getString(map, key);
        if (s == null) {
            return defaultValue;
        }
        try {
            return Enum.valueOf(enumClass, s.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ServerException.validation("Gia tri '" + s + "' khong hop le cho truong '" + key + "'.");
        }
    }

    public static <E extends Enum<E>> E getRequiredEnum(Map<String, Object> map, String key, Class<E> enumClass, String label) {
        E val = getEnum(map, key, enumClass, null);
        if (val == null) {
            throw ServerException.validation("Vui long chon " + label + ".");
        }
        return val;
    }
}
