package client.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SocketClient;

public class RoomController {
    private final SocketClient socketClient;

    public RoomController(SocketClient socketClient) {
        this.socketClient = socketClient;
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

    public List<Map<String, Object>> getAllRooms() throws IOException {
        return socketClient.requestList("GET_ALL_ROOMS", null);
    }

    public List<Map<String, Object>> searchRooms(String keyword, String status) throws IOException {
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        String st = (status == null || "TAT CA".equals(status)) ? "" : status;

        return socketClient.requestList("SEARCH_ROOMS", Map.of("keyword", kw, "status", st));
    }

    public String addRoom(Map<String, Object> roomData) throws IOException {
        socketClient.request("ADD_ROOM", roomData);
        return "Đã thêm phòng.";
    }

    public String updateRoom(Long roomId, Map<String, Object> roomData) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>(roomData);
        payload.put("roomId", roomId);
        socketClient.request("UPDATE_ROOM", payload);
        return "Đã cập nhật phòng.";
    }

    public String deleteRoom(Long roomId) throws IOException {
        socketClient.request("DELETE_ROOM", Map.of("roomId", roomId));
        return "Đã xóa phòng.";
    }
}
