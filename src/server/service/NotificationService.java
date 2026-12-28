package server.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import common.enums.NotificationStatus;
import common.enums.NotificationType;
import common.enums.UserRole;
import common.model.Notification;
import server.dao.InvoiceDao;
import server.dao.NotificationDao;
import server.dao.UserDao;
import server.db.DatabaseConnection;
import server.exception.ServerException;
import server.security.SessionInfo;
import server.util.PayloadUtil;

public class NotificationService {
    private final DatabaseConnection db;
    private final NotificationDao notificationDao;
    private final UserDao userDao;
    private final InvoiceDao invoiceDao;

    public NotificationService(
            DatabaseConnection db,
            NotificationDao notificationDao,
            UserDao userDao,
            InvoiceDao invoiceDao) {
        this.db = db;
        this.notificationDao = notificationDao;
        this.userDao = userDao;
        this.invoiceDao = invoiceDao;
    }

    public List<Notification> getAllNotifications() {
        return db.execute(notificationDao::findAll);
    }

    public List<Notification> getMyNotifications(SessionInfo session) {
        return db.execute(conn -> notificationDao.findByUserId(conn, session.getUserId()));
    }

    public Notification createNotification(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long userId = PayloadUtil.getRequiredLong(map, "userId", "ID tai khoan nhan");
        Long invoiceId = PayloadUtil.getLong(map, "invoiceId");
        NotificationType type = PayloadUtil.getEnum(
                map, "notificationType", NotificationType.class, NotificationType.GENERAL);
        String title = PayloadUtil.getRequiredString(map, "title", "tieu de thong bao");
        String content = PayloadUtil.getRequiredString(map, "content", "noi dung thong bao");
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime scheduledAt = PayloadUtil.getLocalDateTime(map, "scheduledAt");
        if (scheduledAt == null) {
            scheduledAt = now;
        }
        LocalDateTime finalScheduledAt = scheduledAt;

        return db.executeInTransaction(conn -> {
            if (userDao.findById(conn, userId) == null) {
                throw ServerException.validation("Tai khoan nhan ID = " + userId + " khong ton tai.");
            }
            if (invoiceId != null && invoiceDao.findById(conn, invoiceId) == null) {
                throw ServerException.validation("Hoa don ID = " + invoiceId + " khong ton tai.");
            }
            Notification n = new Notification();
            n.setUserId(userId);
            n.setInvoiceId(invoiceId);
            n.setNotificationType(type);
            n.setTitle(title);
            n.setContent(content);
            n.setScheduledAt(finalScheduledAt);
            n.setSentAt(now);
            n.setStatus(NotificationStatus.SENT);
            Long id = notificationDao.insert(conn, n);
            return notificationDao.findById(conn, id);
        });
    }

    public Notification markAsRead(SessionInfo session, Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long notificationId = PayloadUtil.getRequiredLong(map, "notificationId", "ID thong bao");

        return db.executeInTransaction(conn -> {
            Notification n = notificationDao.findById(conn, notificationId);
            if (n == null) {
                throw ServerException.notFound("Khong tim thay thong bao.");
            }
            if (session.getRole() != UserRole.ADMIN && !session.getUserId().equals(n.getUserId())) {
                throw ServerException.forbidden("Ban khong co quyen danh dau thong bao cua nguoi khac.");
            }
            if (n.getReadAt() == null) {
                notificationDao.markAsRead(conn, notificationId, LocalDateTime.now());
            }
            return notificationDao.findById(conn, notificationId);
        });
    }
}
