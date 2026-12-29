package client.controller;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import client.network.SocketClient;

public class NotificationController {
    private final SocketClient socketClient;

    public NotificationController(SocketClient socketClient) {
        this.socketClient = socketClient;
    }

    public String validate(String userIdStr, String invoiceIdStr, String title, String content) {
        try {
            if (Long.parseLong(userIdStr.trim()) <= 0) {
                return "ID tài khoản nhận phải lớn hơn 0.";
            }
        } catch (Exception e) {
            return "ID tài khoản nhận không hợp lệ.";
        }
        if (invoiceIdStr != null && !invoiceIdStr.trim().isEmpty()) {
            try {
                if (Long.parseLong(invoiceIdStr.trim()) <= 0) {
                    return "ID hóa đơn phải lớn hơn 0.";
                }
            } catch (NumberFormatException e) {
                return "ID hóa đơn không hợp lệ.";
            }
        }
        if (title == null || title.trim().isEmpty()) {
            return "Nhập tiêu đề thông báo.";
        }
        if (content == null || content.trim().isEmpty()) {
            return "Nhập nội dung thông báo.";
        }
        return null;
    }

    public List<Map<String, Object>> getNotifications(boolean myOnly) throws IOException {
        String action = myOnly ? "GET_MY_NOTIFICATIONS" : "GET_ALL_NOTIFICATIONS";
        return socketClient.requestList(action, null);
    }

    public String createNotification(Map<String, Object> data) throws IOException {
        socketClient.request("CREATE_NOTIFICATION", data);
        return "Đã gửi thông báo.";
    }

    public String markAsRead(Long notificationId) throws IOException {
        socketClient.request("MARK_NOTIFICATION_READ", Map.of("notificationId", notificationId));
        return "Đã đánh dấu đã đọc.";
    }
}
