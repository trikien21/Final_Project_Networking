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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import common.enums.ContractStatus;
import common.model.Contract;

public class ContractDao {
    private static final String SELECT_CONTRACT =
            "SELECT c.contract_id, c.contract_code, c.room_id, c.tenant_id, c.start_date, c.end_date, "
                    + "c.monthly_rent, c.deposit_amount, c.payment_due_day, c.status, c.terms, c.created_by, "
                    + "c.created_at, c.updated_at, r.room_code, t.full_name AS tenant_name "
                    + "FROM contracts c "
                    + "LEFT JOIN rooms r ON c.room_id = r.room_id "
                    + "LEFT JOIN tenants t ON c.tenant_id = t.tenant_id";

    public List<Contract> findAll(Connection conn) throws SQLException {
        String sql = SELECT_CONTRACT + " ORDER BY c.contract_id DESC";
        List<Contract> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapContract(rs));
            }
        }
        return list;
    }

    public Contract findById(Connection conn, Long contractId) throws SQLException {
        return findById(conn, contractId, false);
    }

    public Contract findById(Connection conn, Long contractId, boolean forUpdate) throws SQLException {
        String sql = SELECT_CONTRACT + " WHERE c.contract_id = ?" + (forUpdate ? " FOR UPDATE" : "");
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, contractId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapContract(rs) : null;
            }
        }
    }

    public boolean hasHistory(Connection conn, Long contractId) throws SQLException {
        String sql = "SELECT EXISTS(SELECT 1 FROM invoices WHERE contract_id = ?) "
                + "OR EXISTS(SELECT 1 FROM utility_readings WHERE contract_id = ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, contractId);
            ps.setLong(2, contractId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBoolean(1);
            }
        }
    }

    public List<Contract> findByTenantId(Connection conn, Long tenantId) throws SQLException {
        String sql = SELECT_CONTRACT + " WHERE c.tenant_id = ? ORDER BY c.contract_id DESC";
        List<Contract> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapContract(rs));
                }
            }
        }
        return list;
    }

    public Map<String, Object> findProfileByTenantId(Connection conn, Long tenantId) throws SQLException {
        String sql = "SELECT t.full_name, t.national_id, t.phone, t.email, "
                + "r.room_code, r.floor, r.area_m2, "
                + "c.monthly_rent, c.contract_code, c.status AS contract_status "
                + "FROM tenants t "
                + "LEFT JOIN contracts c ON c.contract_id = ("
                + "    SELECT c2.contract_id FROM contracts c2 "
                + "    WHERE c2.tenant_id = t.tenant_id "
                + "    ORDER BY CASE WHEN c2.status = 'ACTIVE' THEN 0 ELSE 1 END, c2.start_date DESC, c2.contract_id DESC "
                + "    LIMIT 1"
                + ") "
                + "LEFT JOIN rooms r ON c.room_id = r.room_id "
                + "WHERE t.tenant_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Map<String, Object> profile = new LinkedHashMap<>();
                profile.put("fullName", rs.getString("full_name"));
                profile.put("nationalId", rs.getString("national_id"));
                profile.put("phone", rs.getString("phone"));
                profile.put("email", rs.getString("email"));
                profile.put("roomCode", rs.getString("room_code"));
                int floor = rs.getInt("floor");
                profile.put("floor", rs.wasNull() ? null : floor);
                profile.put("areaM2", rs.getBigDecimal("area_m2"));
                profile.put("monthlyRent", rs.getBigDecimal("monthly_rent"));
                profile.put("contractCode", rs.getString("contract_code"));
                profile.put("contractStatus", rs.getString("contract_status"));
                return profile;
            }
        }
    }

    public boolean existsByContractCode(Connection conn, String code, Long excludeContractId) throws SQLException {
        String sql = excludeContractId == null
                ? "SELECT 1 FROM contracts WHERE contract_code = ? LIMIT 1"
                : "SELECT 1 FROM contracts WHERE contract_code = ? AND contract_id <> ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            if (excludeContractId != null) {
                ps.setLong(2, excludeContractId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * DB-03: Kiem tra trung khoang thoi gian voi hop dong ACTIVE khac cua cung phong.
     * Giao nhau khi NOT (existing.end_date < startDate OR existing.start_date > endDate).
     */
    public boolean hasOverlappingActiveContract(
            Connection conn, Long roomId, LocalDate startDate, LocalDate endDate, Long excludeContractId)
            throws SQLException {
        String sql = excludeContractId == null
                ? "SELECT 1 FROM contracts WHERE room_id = ? AND status = 'ACTIVE' "
                        + "AND NOT (end_date < ? OR start_date > ?) LIMIT 1 FOR UPDATE"
                : "SELECT 1 FROM contracts WHERE room_id = ? AND status = 'ACTIVE' "
                        + "AND contract_id <> ? AND NOT (end_date < ? OR start_date > ?) LIMIT 1 FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            int idx = 1;
            ps.setLong(idx++, roomId);
            if (excludeContractId != null) {
                ps.setLong(idx++, excludeContractId);
            }
            ps.setDate(idx++, Date.valueOf(startDate));
            ps.setDate(idx, Date.valueOf(endDate));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public int countActiveContractsByRoom(Connection conn, Long roomId, Long excludeContractId) throws SQLException {
        String sql = excludeContractId == null
                ? "SELECT COUNT(*) FROM contracts WHERE room_id = ? AND status = 'ACTIVE'"
                : "SELECT COUNT(*) FROM contracts WHERE room_id = ? AND status = 'ACTIVE' AND contract_id <> ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, roomId);
            if (excludeContractId != null) {
                ps.setLong(2, excludeContractId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public Long insert(Connection conn, Contract c) throws SQLException {
        String sql = "INSERT INTO contracts (contract_code, room_id, tenant_id, start_date, end_date, "
                + "monthly_rent, deposit_amount, payment_due_day, status, terms, created_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindContract(ps, c);
            if (c.getCreatedBy() != null) {
                ps.setLong(11, c.getCreatedBy());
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
        throw new SQLException("Khong lay duoc contract_id sau khi tao hop dong.");
    }

    public int update(Connection conn, Contract c) throws SQLException {
        String sql = "UPDATE contracts SET contract_code = ?, room_id = ?, tenant_id = ?, start_date = ?, end_date = ?, "
                + "monthly_rent = ?, deposit_amount = ?, payment_due_day = ?, status = ?, terms = ? "
                + "WHERE contract_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindContract(ps, c);
            ps.setLong(11, c.getContractId());
            return ps.executeUpdate();
        }
    }

    public int updateStatus(Connection conn, Long contractId, ContractStatus status) throws SQLException {
        String sql = "UPDATE contracts SET status = ? WHERE contract_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, contractId);
            return ps.executeUpdate();
        }
    }

    private void bindContract(PreparedStatement ps, Contract c) throws SQLException {
        ps.setString(1, c.getContractCode());
        ps.setLong(2, c.getRoomId());
        ps.setLong(3, c.getTenantId());
        ps.setDate(4, Date.valueOf(c.getStartDate()));
        ps.setDate(5, Date.valueOf(c.getEndDate()));
        ps.setBigDecimal(6, c.getMonthlyRent());
        ps.setBigDecimal(7, c.getDepositAmount());
        ps.setInt(8, c.getPaymentDueDay());
        ps.setString(9, c.getStatus().name());
        if (c.getTerms() != null) {
            ps.setString(10, c.getTerms());
        } else {
            ps.setNull(10, Types.VARCHAR);
        }
    }

    private Contract mapContract(ResultSet rs) throws SQLException {
        Contract c = new Contract();
        c.setContractId(rs.getLong("contract_id"));
        c.setContractCode(rs.getString("contract_code"));
        c.setRoomId(rs.getLong("room_id"));
        c.setTenantId(rs.getLong("tenant_id"));
        c.setStartDate(rs.getDate("start_date").toLocalDate());
        c.setEndDate(rs.getDate("end_date").toLocalDate());
        c.setMonthlyRent(rs.getBigDecimal("monthly_rent"));
        c.setDepositAmount(rs.getBigDecimal("deposit_amount"));
        c.setPaymentDueDay(rs.getInt("payment_due_day"));
        c.setStatus(ContractStatus.valueOf(rs.getString("status")));
        c.setTerms(rs.getString("terms"));
        long createdBy = rs.getLong("created_by");
        c.setCreatedBy(rs.wasNull() ? null : createdBy);
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            c.setCreatedAt(created.toLocalDateTime());
        }
        Timestamp updated = rs.getTimestamp("updated_at");
        if (updated != null) {
            c.setUpdatedAt(updated.toLocalDateTime());
        }
        c.setRoomCode(rs.getString("room_code"));
        c.setTenantName(rs.getString("tenant_name"));
        return c;
    }
}
