package server.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import common.enums.UserRole;
import common.enums.UserStatus;
import common.model.User;

public class UserDao {

    public static class UserAuthRecord {
        private final User user;
        private final String passwordHash;

        public UserAuthRecord(User user, String passwordHash) {
            this.user = user;
            this.passwordHash = passwordHash;
        }

        public User getUser() {
            return user;
        }

        public String getPasswordHash() {
            return passwordHash;
        }
    }

    private static final String SELECT_USER =
            "SELECT user_id, username, role, tenant_id, status, created_at, updated_at FROM users";
    private static final String SELECT_USER_AUTH =
            "SELECT user_id, username, password_hash, role, tenant_id, status, created_at, updated_at FROM users";

    public UserAuthRecord findByUsernameWithPassword(Connection conn, String username) throws SQLException {
        String sql = SELECT_USER_AUTH + " WHERE username = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new UserAuthRecord(mapUser(rs), rs.getString("password_hash"));
                }
                return null;
            }
        }
    }

    public UserAuthRecord findByIdWithPassword(Connection conn, Long userId) throws SQLException {
        String sql = SELECT_USER_AUTH + " WHERE user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new UserAuthRecord(mapUser(rs), rs.getString("password_hash"));
                }
                return null;
            }
        }
    }

    public User findById(Connection conn, Long userId) throws SQLException {
        String sql = SELECT_USER + " WHERE user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapUser(rs) : null;
            }
        }
    }

    public List<User> findAll(Connection conn) throws SQLException {
        String sql = SELECT_USER + " ORDER BY user_id ASC";
        List<User> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapUser(rs));
            }
        }
        return list;
    }

    public boolean existsByUsername(Connection conn, String username) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE username = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existsByTenantId(Connection conn, Long tenantId) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE tenant_id = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Long insert(Connection conn, User user, String passwordHash) throws SQLException {
        String sql = "INSERT INTO users (username, password_hash, role, tenant_id, status) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, passwordHash);
            ps.setString(3, user.getRole().name());
            if (user.getTenantId() != null) {
                ps.setLong(4, user.getTenantId());
            } else {
                ps.setNull(4, Types.BIGINT);
            }
            ps.setString(5, user.getStatus().name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Khong lay duoc user_id sau khi tao tai khoan.");
    }

    public int updateStatus(Connection conn, Long userId, UserStatus status) throws SQLException {
        String sql = "UPDATE users SET status = ? WHERE user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, userId);
            return ps.executeUpdate();
        }
    }

    public int updatePasswordHash(Connection conn, Long userId, String newPasswordHash) throws SQLException {
        String sql = "UPDATE users SET password_hash = ? WHERE user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newPasswordHash);
            ps.setLong(2, userId);
            return ps.executeUpdate();
        }
    }

    private User mapUser(ResultSet rs) throws SQLException {
        User u = new User();
        u.setUserId(rs.getLong("user_id"));
        u.setUsername(rs.getString("username"));
        u.setRole(UserRole.valueOf(rs.getString("role")));
        long tenantId = rs.getLong("tenant_id");
        u.setTenantId(rs.wasNull() ? null : tenantId);
        u.setStatus(UserStatus.valueOf(rs.getString("status")));
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            u.setCreatedAt(created.toLocalDateTime());
        }
        Timestamp updated = rs.getTimestamp("updated_at");
        if (updated != null) {
            u.setUpdatedAt(updated.toLocalDateTime());
        }
        return u;
    }
}
