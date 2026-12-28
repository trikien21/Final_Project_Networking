package client.controller;

import client.Vietnamese;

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
        demoRooms.add(createDemoRoom("P101", 1, "20.5", "3000000", 2, "OCCUPIED", "Phòng có ban công"));
        demoRooms.add(createDemoRoom("P102", 1, "18.0", "2700000", 2, "AVAILABLE", "Phòng tầng 1 gần cầu thang"));
        demoRooms.add(createDemoRoom("P201", 2, "25.0", "3500000", 3, "AVAILABLE", "Phòng rộng, có gác xép"));
        demoRooms.add(createDemoRoom("P202", 2, "22.0", "3200000", 2, "MAINTENANCE", "Đang sửa điều hòa"));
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
            return "Nhập mã phòng, ví dụ P101.";
        }
        if (floorStr != null && !floorStr.trim().isEmpty()) {
            try {
                Integer.parseInt(floorStr.trim());
            } catch (NumberFormatException e) {
                return "Tầng phải là số nguyên.";
            }
        }
        if (areaStr != null && !areaStr.trim().isEmpty()) {
            try {
                BigDecimal area = new BigDecimal(areaStr.trim());
                if (area.compareTo(BigDecimal.ZERO) <= 0) {
                    return "Diện tích phải lớn hơn 0.";
                }
            } catch (NumberFormatException e) {
                return "Diện tích không hợp lệ.";
            }
        }
        if (rentStr == null || rentStr.trim().isEmpty()) {
            return "Nhập giá thuê cơ bản.";
        }
        try {
            BigDecimal rent = new BigDecimal(rentStr.trim());
            if (rent.compareTo(BigDecimal.ZERO) < 0) {
                return "Giá thuê không được âm.";
            }
        } catch (NumberFormatException e) {
            return "Giá thuê phải là số hợp lệ.";
        }
        try {
            int maxOcc = Integer.parseInt(maxOccStr.trim());
            if (maxOcc <= 0) {
                return "Số người tối đa phải lớn hơn 0.";
            }
        } catch (Exception e) {
            return "Số người tối đa phải là số nguyên dương.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllRooms() throws IOException {
        if (isDemoMode()) {
            return new ArrayList<>(demoRooms);
        }
        Map<String, Object> res = socketClient.sendRequest("GET_ALL_ROOMS", getToken(), null);
        Vietnamese.checkSuccess(res);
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
        Vietnamese.checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    public String addRoom(Map<String, Object> roomData) throws IOException {
        if (isDemoMode()) {
            String newCode = String.valueOf(roomData.get("roomCode"));
            for (Map<String, Object> r : demoRooms) {
                if (newCode.equalsIgnoreCase(String.valueOf(r.get("roomCode")))) {
                    throw new IOException("Mã phòng " + newCode + " đã tồn tại.");
                }
            }
            Map<String, Object> copy = new LinkedHashMap<>(roomData);
            copy.put("roomId", demoNextId++);
            demoRooms.add(copy);
            return "Đã thêm phòng (xem thử).";
        }
        Map<String, Object> res = socketClient.sendRequest("ADD_ROOM", getToken(), roomData);
        Vietnamese.checkSuccess(res);
        return "Đã thêm phòng.";
    }

    public String updateRoom(Long roomId, Map<String, Object> roomData) throws IOException {
        if (isDemoMode()) {
            for (Map<String, Object> r : demoRooms) {
                if (roomId.equals(toLong(r.get("roomId")))) {
                    r.putAll(roomData);
                    r.put("roomId", roomId);
                    return "Đã cập nhật phòng (xem thử).";
                }
            }
            throw new IOException("Không tìm thấy phòng cần cập nhật.");
        }
        Map<String, Object> payload = new LinkedHashMap<>(roomData);
        payload.put("roomId", roomId);
        Map<String, Object> res = socketClient.sendRequest("UPDATE_ROOM", getToken(), payload);
        Vietnamese.checkSuccess(res);
        return "Đã cập nhật phòng.";
    }

    public String deleteRoom(Long roomId) throws IOException {
        if (isDemoMode()) {
            boolean removed = demoRooms.removeIf(r -> roomId.equals(toLong(r.get("roomId"))));
            if (!removed) {
                throw new IOException("Không tìm thấy phòng cần xóa.");
            }
            return "Đã xóa phòng (xem thử).";
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("roomId", roomId);
        Map<String, Object> res = socketClient.sendRequest("DELETE_ROOM", getToken(), payload);
        Vietnamese.checkSuccess(res);
        return "Đã xóa phòng.";
    }

    private String getToken() {
        return SessionManager.getInstance().getToken();
    }

    private Long toLong(Object val) {
        if (val instanceof Number) {
            return ((Number) val).longValue();
        }
        return null;
    }
}