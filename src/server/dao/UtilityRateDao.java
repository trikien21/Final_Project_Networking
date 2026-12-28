package server.dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import common.enums.UtilityType;
import common.model.UtilityRate;

public class UtilityRateDao {
    private static final String SELECT_RATE =
            "SELECT rate_id, utility_type, unit, price_per_unit, effective_from, created_by, created_at FROM utility_rates";

    public List<UtilityRate> findAll(Connection conn) throws SQLException {
        String sql = SELECT_RATE + " ORDER BY effective_from DESC, rate_id DESC";
        List<UtilityRate> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRate(rs));
            }
        }
        return list;
    }

    public UtilityRate findById(Connection conn, Long rateId) throws SQLException {
        String sql = SELECT_RATE + " WHERE rate_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, rateId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRate(rs) : null;
            }
        }
    }

    public boolean existsByTypeAndEffectiveFrom(Connection conn, UtilityType type, LocalDate effectiveFrom)
            throws SQLException {
        String sql = "SELECT 1 FROM utility_rates WHERE utility_type = ? AND effective_from = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, type.name());
            ps.setDate(2, Date.valueOf(effectiveFrom));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Long insert(Connection conn, UtilityRate rate) throws SQLException {
        String sql = "INSERT INTO utility_rates (utility_type, unit, price_per_unit, effective_from, created_by) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, rate.getUtilityType().name());
            ps.setString(2, rate.getUnit());
            ps.setBigDecimal(3, rate.getPricePerUnit());
            ps.setDate(4, Date.valueOf(rate.getEffectiveFrom()));
            if (rate.getCreatedBy() != null) {
                ps.setLong(5, rate.getCreatedBy());
            } else {
                ps.setNull(5, Types.BIGINT);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Khong lay duoc rate_id sau khi them don gia.");
    }

    private UtilityRate mapRate(ResultSet rs) throws SQLException {
        UtilityRate r = new UtilityRate();
        r.setRateId(rs.getLong("rate_id"));
        r.setUtilityType(UtilityType.valueOf(rs.getString("utility_type")));
        r.setUnit(rs.getString("unit"));
        r.setPricePerUnit(rs.getBigDecimal("price_per_unit"));
        r.setEffectiveFrom(rs.getDate("effective_from").toLocalDate());
        long createdBy = rs.getLong("created_by");
        r.setCreatedBy(rs.wasNull() ? null : createdBy);
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            r.setCreatedAt(created.toLocalDateTime());
        }
        return r;
    }
}
