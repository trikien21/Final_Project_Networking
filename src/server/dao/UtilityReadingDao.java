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

import common.model.UtilityReading;

public class UtilityReadingDao {
    private static final String SELECT_READING =
            "SELECT reading_id, meter_id, contract_id, rate_id, billing_month, reading_date, "
                    + "previous_reading, current_reading, consumption, unit_price, amount, recorded_by, created_at "
                    + "FROM utility_readings";

    public List<UtilityReading> findAll(Connection conn) throws SQLException {
        String sql = SELECT_READING + " ORDER BY billing_month DESC, reading_id DESC";
        List<UtilityReading> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapReading(rs));
            }
        }
        return list;
    }

    public UtilityReading findById(Connection conn, Long readingId) throws SQLException {
        String sql = SELECT_READING + " WHERE reading_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, readingId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapReading(rs) : null;
            }
        }
    }

    public boolean existsByMeterAndBillingMonth(Connection conn, Long meterId, LocalDate billingMonth)
            throws SQLException {
        String sql = "SELECT 1 FROM utility_readings WHERE meter_id = ? AND billing_month = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, meterId);
            ps.setDate(2, Date.valueOf(billingMonth));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Long insert(Connection conn, UtilityReading r) throws SQLException {
        String sql = "INSERT INTO utility_readings (meter_id, contract_id, rate_id, billing_month, reading_date, "
                + "previous_reading, current_reading, consumption, unit_price, amount, recorded_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, r.getMeterId());
            ps.setLong(2, r.getContractId());
            ps.setLong(3, r.getRateId());
            ps.setDate(4, Date.valueOf(r.getBillingMonth()));
            ps.setDate(5, Date.valueOf(r.getReadingDate()));
            ps.setBigDecimal(6, r.getPreviousReading());
            ps.setBigDecimal(7, r.getCurrentReading());
            ps.setBigDecimal(8, r.getConsumption());
            ps.setBigDecimal(9, r.getUnitPrice());
            ps.setBigDecimal(10, r.getAmount());
            if (r.getRecordedBy() != null) {
                ps.setLong(11, r.getRecordedBy());
            } else {
                ps.setNull(11, Types.BIGINT);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Khong lay duoc reading_id sau khi ghi chi so.");
    }

    private UtilityReading mapReading(ResultSet rs) throws SQLException {
        UtilityReading r = new UtilityReading();
        r.setReadingId(rs.getLong("reading_id"));
        r.setMeterId(rs.getLong("meter_id"));
        r.setContractId(rs.getLong("contract_id"));
        r.setRateId(rs.getLong("rate_id"));
        r.setBillingMonth(rs.getDate("billing_month").toLocalDate());
        r.setReadingDate(rs.getDate("reading_date").toLocalDate());
        r.setPreviousReading(rs.getBigDecimal("previous_reading"));
        r.setCurrentReading(rs.getBigDecimal("current_reading"));
        r.setConsumption(rs.getBigDecimal("consumption"));
        r.setUnitPrice(rs.getBigDecimal("unit_price"));
        r.setAmount(rs.getBigDecimal("amount"));
        long recordedBy = rs.getLong("recorded_by");
        r.setRecordedBy(rs.wasNull() ? null : recordedBy);
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            r.setCreatedAt(created.toLocalDateTime());
        }
        return r;
    }
}
