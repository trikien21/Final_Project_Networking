package client.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SessionManager;
import client.network.SocketClient;

public class RoomController {
    private final SocketClient socketClient;

    private final List<Map<String, Object>> demoRooms = new ArrayList<>();
    private long demoNextId = 1;

    public RoomController(SocketClient socketClient) {
        this.socketClient = socketClient;
        initDemoData();
    }

    private void initDemoData() {
        demoRooms.add(createDemoRoom("P101", 1, "20.5", "3000000", 2, "OCCUPIED", "Phong co ban cong"));
        demoRooms.add(createDemoRoom("P102", 1, "18.0", "2700000", 2, "AVAILABLE", "Phong tang 1 gan cau thang"));
        demoRooms.add(createDemoRoom("P201", 2, "25.0", "3500000", 3, "AVAILABLE", "Phong rong, co gac xep"));
        demoRooms.add(createDemoRoom("P202", 2, "22.0", "3200000", 2, "MAINTENANCE", "Dang sua dieu hoa"));
    }

    private Map<String, Object> createDemoRoom(
            String code, Integer floor, String area, String rent, int maxOcc, String status, String desc) {
        Map<String, Object> room = new LinkedHashMap<>();
        room.put("roomId", demoNextId++);
        room.put("roomCode", code);
        room.put("floor", floor);
        room.put("areaM2", new BigDecimal(area));
        room.put("baseRent", new BigDecimal(rent));
        room.put("maxOccupants", maxOcc);
        room.put("status", status);
        room.put("description", desc);
        return room;
    }

    private boolean isDemoMode() {
        return "DEMO_TOKEN".equals(SessionManager.getInstance().getToken());
    }

    public String validate(String roomCode, String floorStr, String areaStr, String rentStr, String maxOccStr) {
        if (roomCode == null || roomCode.trim().isEmpty()) {
            return "Vui long nhap ma phong (vi du: P101).";
        }
        if (floorStr != null && !floorStr.trim().isEmpty()) {
            try {
                Integer.parseInt(floorStr.trim());
            } catch (NumberFormatException e) {
                return "Tang phai la so nguyen.";
            }
        }
        if (areaStr != null && !areaStr.trim().isEmpty()) {
            try {
                BigDecimal area = new BigDecimal(areaStr.trim());
                if (area.compareTo(BigDecimal.ZERO) <= 0) {
                    return "Dien tich phai lon hon 0.";
                }
            } catch (NumberFormatException e) {
                return "Dien tich khong hop le.";
            }
        }
        if (rentStr == null || rentStr.trim().isEmpty()) {
            return "Vui long nhap gia thue co ban.";
        }
        try {
            BigDecimal rent = new BigDecimal(rentStr.trim());
            if (rent.compareTo(BigDecimal.ZERO) < 0) {
                return "Gia thue khong duoc am.";
            }
        } catch (NumberFormatException e) {
            return "Gia thue phai la so hop le.";
        }
        try {
            int maxOcc = Integer.parseInt(maxOccStr.trim());
            if (maxOcc <= 0) {
                return "So nguoi toi da phai lon hon 0.";
            }
        } catch (Exception e) {
            return "So nguoi toi da phai la so nguyen duong.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllRooms() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(demoRooms);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_ALL_ROOMS", getToken(), null);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> searchRooms(String keyword, String status) throws IOException {
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        String st = (status == null || "TAT CA".equals(status)) ? "" : status;

        if (isDemoMode()) {
            List<Map<String, Object>> result = new ArrayList<>();
            for (Map<String, Object> room : demoRooms) {
                String code = String.valueOf(room.getOrDefault("roomCode", "")).toLowerCase();
                String desc = String.valueOf(room.getOrDefault("description", "")).toLowerCase();
                String roomStatus = String.valueOf(room.getOrDefault("status", ""));

                boolean matchKw = kw.isEmpty() || code.contains(kw) || desc.contains(kw);
                boolean matchSt = st.isEmpty() || st.equals(roomStatus);
                if (matchKw && matchSt) {
                    result.add(room);
                }
            }
            return result;
        }

        Map<String, Object> filter = new LinkedHashMap<>();
        filter.put("keyword", kw);
        filter.put("status", st);
        Map<String, Object> res = socketClient.sendRequest("SEARCH_ROOMS", getToken(), filter);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    public String addRoom(Map<String, Object> roomData) throws IOException {
        if (isDemoMode()) {
            String newCode = String.valueOf(roomData.get("roomCode"));
            for (Map<String, Object> r : demoRooms) {
                if (newCode.equalsIgnoreCase(String.valueOf(r.get("roomCode")))) {
                    throw new IOException("Ma phong " + newCode + " da ton tai.");
                }
            }
            Map<String, Object> copy = new LinkedHashMap<>(roomData);
            copy.put("roomId", demoNextId++);
            demoRooms.add(copy);
            return "Them phong thanh cong (Demo).";
        }
        Map<String, Object> res = socketClient.sendRequest("ADD_ROOM", getToken(), roomData);
        checkSuccess(res);
        return getMessage(res, "Them phong thanh cong.");
    }

    public String updateRoom(Long roomId, Map<String, Object> roomData) throws IOException {
        if (isDemoMode()) {
            for (Map<String, Object> r : demoRooms) {
                if (roomId.equals(toLong(r.get("roomId")))) {
                    r.putAll(roomData);
                    r.put("roomId", roomId);
                    return "Cap nhat phong thanh cong (Demo).";
                }
            }
            throw new IOException("Khong tim thay phong can cap nhat.");
        }
        Map<String, Object> payload = new LinkedHashMap<>(roomData);
        payload.put("roomId", roomId);
        Map<String, Object> res = socketClient.sendRequest("UPDATE_ROOM", getToken(), payload);
        checkSuccess(res);
        return getMessage(res, "Cap nhat phong thanh cong.");
    }

    public String deleteRoom(Long roomId) throws IOException {
        if (isDemoMode()) {
            boolean removed = demoRooms.removeIf(r -> roomId.equals(toLong(r.get("roomId"))));
            if (!removed) {
                throw new IOException("Khong tim thay phong can xoa.");
            }
            return "Xoa phong thanh cong (Demo).";
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("roomId", roomId);
        Map<String, Object> res = socketClient.sendRequest("DELETE_ROOM", getToken(), payload);
        checkSuccess(res);
        return getMessage(res, "Xoa phong thanh cong.");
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
        return null;
    }
}