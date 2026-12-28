package server.dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import common.enums.MeterStatus;
import common.enums.UtilityType;
import common.model.UtilityMeter;

public class UtilityMeterDao {
    private static final String SELECT_METER =
            "SELECT meter_id, room_id, utility_type, meter_number, installed_at, removed_at, status FROM utility_meters";

    public List<UtilityMeter> findAll(Connection conn) throws SQLException {
        String sql = SELECT_METER + " ORDER BY meter_id ASC";
        List<UtilityMeter> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapMeter(rs));
            }
        }
        return list;
    }

    public UtilityMeter findById(Connection conn, Long meterId) throws SQLException {
        String sql = SELECT_METER + " WHERE meter_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, meterId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapMeter(rs) : null;
            }
        }
    }

    public boolean existsByMeterNumber(Connection conn, String meterNumber) throws SQLException {
        String sql = "SELECT 1 FROM utility_meters WHERE meter_number = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, meterNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Long insert(Connection conn, UtilityMeter meter) throws SQLException {
        String sql = "INSERT INTO utility_meters (room_id, utility_type, meter_number, installed_at, removed_at, status) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, meter.getRoomId());
            ps.setString(2, meter.getUtilityType().name());
            ps.setString(3, meter.getMeterNumber());
            ps.setDate(4, Date.valueOf(meter.getInstalledAt()));
            if (meter.getRemovedAt() != null) {
                ps.setDate(5, Date.valueOf(meter.getRemovedAt()));
            } else {
                ps.setNull(5, Types.DATE);
            }
            ps.setString(6, meter.getStatus().name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Khong lay duoc meter_id sau khi them dong ho.");
    }

    private UtilityMeter mapMeter(ResultSet rs) throws SQLException {
        UtilityMeter m = new UtilityMeter();
        m.setMeterId(rs.getLong("meter_id"));
        m.setRoomId(rs.getLong("room_id"));
        m.setUtilityType(UtilityType.valueOf(rs.getString("utility_type")));
        m.setMeterNumber(rs.getString("meter_number"));
        m.setInstalledAt(rs.getDate("installed_at").toLocalDate());
        Date removed = rs.getDate("removed_at");
        if (removed != null) {
            m.setRemovedAt(removed.toLocalDate());
        }
        m.setStatus(MeterStatus.valueOf(rs.getString("status")));
        return m;
    }
}
