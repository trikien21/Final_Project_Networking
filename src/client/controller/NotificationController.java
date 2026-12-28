package client.controller;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.network.SessionManager;
import client.network.SocketClient;

public class NotificationController {
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final SocketClient socketClient;

    private static final List<Map<String, Object>> DEMO_NOTIFICATIONS = new ArrayList<>();
    private static long demoNextId = 1;
    private static boolean demoInitialized = false;

    public NotificationController(SocketClient socketClient) {
        this.socketClient = socketClient;
        initDemoDataOnce();
    }

    private static synchronized void initDemoDataOnce() {
        if (demoInitialized) {
            return;
        }
        demoInitialized = true;
        DEMO_NOTIFICATIONS.add(createDemoNoti(
                2L, 1L, "INVOICE_ISSUED", "Hoa don ky thang 11/2026 da phat hanh",
                "Vui long thanh toan hoa don INV-202611-001 truoc ngay 2026-12-05.", "SENT", null));
        DEMO_NOTIFICATIONS.add(createDemoNoti(
                2L, 1L, "PAYMENT_OVERDUE", "Nhac han hoa don INV-202611-001",
                "Hoa don cua ban con du no chua thanh toan du. Vui long kiem tra lai.", "SENT", null));
    }

    private static Map<String, Object> createDemoNoti(
            Long userId, Long invoiceId, String type, String title, String content, String status, String readAt) {
        String now = LocalDateTime.now().format(DT_FMT);
        Map<String, Object> n = new LinkedHashMap<>();
        n.put("notificationId", demoNextId++);
        n.put("userId", userId);
        n.put("invoiceId", invoiceId);
        n.put("notificationType", type);
        n.put("title", title);
        n.put("content", content);
        n.put("scheduledAt", now);
        n.put("sentAt", now);
        n.put("readAt", readAt);
        n.put("status", status);
        return n;
    }

    private boolean isDemoMode() {
        return "DEMO_TOKEN".equals(SessionManager.getInstance().getToken());
    }

    public String validate(String userIdStr, String invoiceIdStr, String title, String content) {
        try {
            if (Long.parseLong(userIdStr.trim()) <= 0) {
                return "ID tai khoan nhan phai lon hon 0.";
            }
        } catch (Exception e) {
            return "ID tai khoan nhan khong hop le.";
        }
        if (invoiceIdStr != null && !invoiceIdStr.trim().isEmpty()) {
            try {
                if (Long.parseLong(invoiceIdStr.trim()) <= 0) {
                    return "ID hoa don phai lon hon 0.";
                }
            } catch (NumberFormatException e) {
                return "ID hoa don khong hop le.";
            }
        }
        if (title == null || title.trim().isEmpty()) {
            return "Vui long nhap tieu de thong bao.";
        }
        if (content == null || content.trim().isEmpty()) {
            return "Vui long nhap noi dung thong bao.";
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getNotifications(boolean myOnly) throws IOException {
        if (isDemoMode()) {
            if (!myOnly) {
                return new ArrayList<>(DEMO_NOTIFICATIONS);
            }
            Long myUserId = SessionManager.getInstance().getUserId();
            List<Map<String, Object>> result = new ArrayList<>();
            for (Map<String, Object> n : DEMO_NOTIFICATIONS) {
                if (myUserId == null || myUserId.equals(toLong(n.get("userId")))) {
                    result.add(n);
                }
            }
            return result;
        }
        String action = myOnly ? "GET_MY_NOTIFICATIONS" : "GET_ALL_NOTIFICATIONS";
        Map<String, Object> res = socketClient.sendRequest(action, getToken(), null);
        checkSuccess(res);
        Object data = res.get("data");
        return data instanceof List ? (List<Map<String, Object>>) data : new ArrayList<>();
    }

    public String createNotification(Map<String, Object> data) throws IOException {
        if (isDemoMode()) {
            Map<String, Object> created = createDemoNoti(
                    toLong(data.get("userId")),
                    toLong(data.get("invoiceId")),
                    String.valueOf(data.get("notificationType")),
                    String.valueOf(data.get("title")),
                    String.valueOf(data.get("content")),
                    "SENT",
                    null);
            DEMO_NOTIFICATIONS.add(created);
            return "Gui thong bao thanh cong (Demo).";
        }
        Map<String, Object> res = socketClient.sendRequest("CREATE_NOTIFICATION", getToken(), data);
        checkSuccess(res);
        return getMessage(res, "Gui thong bao thanh cong.");
    }

    public String markAsRead(Long notificationId) throws IOException {
        if (isDemoMode()) {
            for (Map<String, Object> n : DEMO_NOTIFICATIONS) {
                if (notificationId.equals(toLong(n.get("notificationId")))) {
                    n.put("readAt", LocalDateTime.now().format(DT_FMT));
                    return "Da danh dau da doc (Demo).";
                }
            }
            throw new IOException("Khong tim thay thong bao.");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("notificationId", notificationId);
        Map<String, Object> res = socketClient.sendRequest("MARK_NOTIFICATION_READ", getToken(), payload);
        checkSuccess(res);
        return getMessage(res, "Da danh dau da doc.");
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