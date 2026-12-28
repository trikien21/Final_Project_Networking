package server.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import common.enums.NotificationStatus;
import common.enums.NotificationType;
import common.model.Notification;

public class NotificationDao {
    private static final String SELECT_NOTIFICATION =
            "SELECT notification_id, user_id, invoice_id, notification_type, title, content, "
                    + "scheduled_at, sent_at, read_at, status, created_at FROM notifications";

    public List<Notification> findAll(Connection conn) throws SQLException {
        String sql = SELECT_NOTIFICATION + " ORDER BY notification_id DESC";
        List<Notification> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapNotification(rs));
            }
        }
        return list;
    }

    public List<Notification> findByUserId(Connection conn, Long userId) throws SQLException {
        String sql = SELECT_NOTIFICATION + " WHERE user_id = ? ORDER BY notification_id DESC";
        List<Notification> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapNotification(rs));
                }
            }
        }
        return list;
    }

    public Notification findById(Connection conn, Long notificationId) throws SQLException {
        String sql = SELECT_NOTIFICATION + " WHERE notification_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, notificationId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapNotification(rs) : null;
            }
        }
    }

    public Long insert(Connection conn, Notification n) throws SQLException {
        String sql = "INSERT INTO notifications (user_id, invoice_id, notification_type, title, content, "
                + "scheduled_at, sent_at, read_at, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, n.getUserId());
            if (n.getInvoiceId() != null) {
                ps.setLong(2, n.getInvoiceId());
            } else {
                ps.setNull(2, Types.BIGINT);
            }
            ps.setString(3, n.getNotificationType().name());
            ps.setString(4, n.getTitle());
            ps.setString(5, n.getContent());
            setNullableTimestamp(ps, 6, n.getScheduledAt());
            setNullableTimestamp(ps, 7, n.getSentAt());
            setNullableTimestamp(ps, 8, n.getReadAt());
            ps.setString(9, n.getStatus().name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Khong lay duoc notification_id sau khi tao thong bao.");
    }

    public int markAsRead(Connection conn, Long notificationId, LocalDateTime readAt) throws SQLException {
        String sql = "UPDATE notifications SET read_at = ? WHERE notification_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(readAt));
            ps.setLong(2, notificationId);
            return ps.executeUpdate();
        }
    }

    private void setNullableTimestamp(PreparedStatement ps, int index, LocalDateTime value) throws SQLException {
        if (value != null) {
            ps.setTimestamp(index, Timestamp.valueOf(value));
        } else {
            ps.setNull(index, Types.TIMESTAMP);
        }
    }

    private Notification mapNotification(ResultSet rs) throws SQLException {
        Notification n = new Notification();
        n.setNotificationId(rs.getLong("notification_id"));
        n.setUserId(rs.getLong("user_id"));
        long invoiceId = rs.getLong("invoice_id");
        n.setInvoiceId(rs.wasNull() ? null : invoiceId);
        n.setNotificationType(NotificationType.valueOf(rs.getString("notification_type")));
        n.setTitle(rs.getString("title"));
        n.setContent(rs.getString("content"));
        Timestamp scheduled = rs.getTimestamp("scheduled_at");
        if (scheduled != null) {
            n.setScheduledAt(scheduled.toLocalDateTime());
        }
        Timestamp sent = rs.getTimestamp("sent_at");
        if (sent != null) {
            n.setSentAt(sent.toLocalDateTime());
        }
        Timestamp read = rs.getTimestamp("read_at");
        if (read != null) {
            n.setReadAt(read.toLocalDateTime());
        }
        n.setStatus(NotificationStatus.valueOf(rs.getString("status")));
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            n.setCreatedAt(created.toLocalDateTime());
        }
        return n;
    }
}
