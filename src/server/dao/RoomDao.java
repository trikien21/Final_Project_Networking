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

import common.enums.RoomStatus;
import common.model.Room;

public class RoomDao {
    private static final String SELECT_ROOM =
            "SELECT room_id, room_code, floor, area_m2, base_rent, max_occupants, status, description, created_at, updated_at FROM rooms";

    public List<Room> findAll(Connection conn) throws SQLException {
        String sql = SELECT_ROOM + " ORDER BY room_id ASC";
        List<Room> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRoom(rs));
            }
        }
        return list;
    }

    public Room findById(Connection conn, Long roomId) throws SQLException {
        String sql = SELECT_ROOM + " WHERE room_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, roomId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRoom(rs) : null;
            }
        }
    }

    public List<Room> search(Connection conn, String keyword, RoomStatus status) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_ROOM).append(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String pattern = "%" + keyword.trim().toLowerCase() + "%";
            sql.append(" AND (LOWER(room_code) LIKE ? OR LOWER(COALESCE(description, '')) LIKE ?)");
            params.add(pattern);
            params.add(pattern);
        }
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status.name());
        }
        sql.append(" ORDER BY room_id ASC");

        List<Room> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRoom(rs));
                }
            }
        }
        return list;
    }

    public boolean existsByRoomCode(Connection conn, String roomCode, Long excludeRoomId) throws SQLException {
        String sql = excludeRoomId == null
                ? "SELECT 1 FROM rooms WHERE room_code = ? LIMIT 1"
                : "SELECT 1 FROM rooms WHERE room_code = ? AND room_id <> ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, roomCode);
            if (excludeRoomId != null) {
                ps.setLong(2, excludeRoomId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Long insert(Connection conn, Room room) throws SQLException {
        String sql = "INSERT INTO rooms (room_code, floor, area_m2, base_rent, max_occupants, status, description) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindRoom(ps, room);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Khong lay duoc room_id sau khi them phong.");
    }

    public int update(Connection conn, Room room) throws SQLException {
        String sql = "UPDATE rooms SET room_code = ?, floor = ?, area_m2 = ?, base_rent = ?, "
                + "max_occupants = ?, status = ?, description = ? WHERE room_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindRoom(ps, room);
            ps.setLong(8, room.getRoomId());
            return ps.executeUpdate();
        }
    }

    public int updateStatus(Connection conn, Long roomId, RoomStatus status) throws SQLException {
        String sql = "UPDATE rooms SET status = ? WHERE room_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, roomId);
            return ps.executeUpdate();
        }
    }

    public boolean hasDependencies(Connection conn, Long roomId) throws SQLException {
        String sql = "SELECT (EXISTS(SELECT 1 FROM contracts WHERE room_id = ?) "
                + "OR EXISTS(SELECT 1 FROM utility_meters WHERE room_id = ?)) AS has_dep";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, roomId);
            ps.setLong(2, roomId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean("has_dep");
            }
        }
    }

    public int delete(Connection conn, Long roomId) throws SQLException {
        String sql = "DELETE FROM rooms WHERE room_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, roomId);
            return ps.executeUpdate();
        }
    }

    private void bindRoom(PreparedStatement ps, Room room) throws SQLException {
        ps.setString(1, room.getRoomCode());
        if (room.getFloor() != null) {
            ps.setInt(2, room.getFloor());
        } else {
            ps.setNull(2, Types.INTEGER);
        }
        if (room.getAreaM2() != null) {
            ps.setBigDecimal(3, room.getAreaM2());
        } else {
            ps.setNull(3, Types.DECIMAL);
        }
        ps.setBigDecimal(4, room.getBaseRent());
        ps.setInt(5, room.getMaxOccupants());
        ps.setString(6, room.getStatus().name());
        if (room.getDescription() != null) {
            ps.setString(7, room.getDescription());
        } else {
            ps.setNull(7, Types.VARCHAR);
        }
    }

    private Room mapRoom(ResultSet rs) throws SQLException {
        Room r = new Room();
        r.setRoomId(rs.getLong("room_id"));
        r.setRoomCode(rs.getString("room_code"));
        int floor = rs.getInt("floor");
        r.setFloor(rs.wasNull() ? null : floor);
        r.setAreaM2(rs.getBigDecimal("area_m2"));
        r.setBaseRent(rs.getBigDecimal("base_rent"));
        r.setMaxOccupants(rs.getInt("max_occupants"));
        r.setStatus(RoomStatus.valueOf(rs.getString("status")));
        r.setDescription(rs.getString("description"));
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            r.setCreatedAt(created.toLocalDateTime());
        }
        Timestamp updated = rs.getTimestamp("updated_at");
        if (updated != null) {
            r.setUpdatedAt(updated.toLocalDateTime());
        }
        return r;
    }
}
