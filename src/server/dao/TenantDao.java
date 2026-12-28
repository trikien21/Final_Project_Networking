package server.dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import common.enums.TenantStatus;
import common.model.Tenant;

public class TenantDao {
    private static final String SELECT_TENANT =
            "SELECT tenant_id, full_name, national_id, phone, email, date_of_birth, address, status, created_at, updated_at FROM tenants";

    public List<Tenant> findAll(Connection conn) throws SQLException {
        String sql = SELECT_TENANT + " ORDER BY tenant_id ASC";
        List<Tenant> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapTenant(rs));
            }
        }
        return list;
    }

    public Tenant findById(Connection conn, Long tenantId) throws SQLException {
        String sql = SELECT_TENANT + " WHERE tenant_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapTenant(rs) : null;
            }
        }
    }

    public List<Tenant> search(Connection conn, String keyword, TenantStatus status) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_TENANT).append(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String pattern = "%" + keyword.trim().toLowerCase() + "%";
            sql.append(" AND (LOWER(full_name) LIKE ? OR LOWER(phone) LIKE ? OR LOWER(COALESCE(national_id, '')) LIKE ?)");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status.name());
        }
        sql.append(" ORDER BY tenant_id ASC");

        List<Tenant> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapTenant(rs));
                }
            }
        }
        return list;
    }

    public boolean existsByNationalId(Connection conn, String nationalId, Long excludeTenantId) throws SQLException {
        if (nationalId == null || nationalId.trim().isEmpty()) {
            return false;
        }
        String sql = excludeTenantId == null
                ? "SELECT 1 FROM tenants WHERE national_id = ? LIMIT 1"
                : "SELECT 1 FROM tenants WHERE national_id = ? AND tenant_id <> ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nationalId.trim());
            if (excludeTenantId != null) {
                ps.setLong(2, excludeTenantId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Long insert(Connection conn, Tenant tenant) throws SQLException {
        String sql = "INSERT INTO tenants (full_name, national_id, phone, email, date_of_birth, address, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindTenant(ps, tenant);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Khong lay duoc tenant_id sau khi them nguoi thue.");
    }

    public int update(Connection conn, Tenant tenant) throws SQLException {
        String sql = "UPDATE tenants SET full_name = ?, national_id = ?, phone = ?, email = ?, "
                + "date_of_birth = ?, address = ?, status = ? WHERE tenant_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindTenant(ps, tenant);
            ps.setLong(8, tenant.getTenantId());
            return ps.executeUpdate();
        }
    }

    public boolean hasDependencies(Connection conn, Long tenantId) throws SQLException {
        String sql = "SELECT (EXISTS(SELECT 1 FROM contracts WHERE tenant_id = ?) "
                + "OR EXISTS(SELECT 1 FROM users WHERE tenant_id = ?)) AS has_dep";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, tenantId);
            ps.setLong(2, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean("has_dep");
            }
        }
    }

    public int delete(Connection conn, Long tenantId) throws SQLException {
        String sql = "DELETE FROM tenants WHERE tenant_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, tenantId);
            return ps.executeUpdate();
        }
    }

    private void bindTenant(PreparedStatement ps, Tenant tenant) throws SQLException {
        ps.setString(1, tenant.getFullName());
        setNullableString(ps, 2, tenant.getNationalId());
        ps.setString(3, tenant.getPhone());
        setNullableString(ps, 4, tenant.getEmail());
        if (tenant.getDateOfBirth() != null) {
            ps.setDate(5, Date.valueOf(tenant.getDateOfBirth()));
        } else {
            ps.setNull(5, Types.DATE);
        }
        setNullableString(ps, 6, tenant.getAddress());
        ps.setString(7, tenant.getStatus().name());
    }

    private void setNullableString(PreparedStatement ps, int index, String value) throws SQLException {
        if (value != null && !value.trim().isEmpty()) {
            ps.setString(index, value.trim());
        } else {
            ps.setNull(index, Types.VARCHAR);
        }
    }

    private Tenant mapTenant(ResultSet rs) throws SQLException {
        Tenant t = new Tenant();
        t.setTenantId(rs.getLong("tenant_id"));
        t.setFullName(rs.getString("full_name"));
        t.setNationalId(rs.getString("national_id"));
        t.setPhone(rs.getString("phone"));
        t.setEmail(rs.getString("email"));
        Date dob = rs.getDate("date_of_birth");
        if (dob != null) {
            t.setDateOfBirth(dob.toLocalDate());
        }
        t.setAddress(rs.getString("address"));
        t.setStatus(TenantStatus.valueOf(rs.getString("status")));
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            t.setCreatedAt(created.toLocalDateTime());
        }
        Timestamp updated = rs.getTimestamp("updated_at");
        if (updated != null) {
            t.setUpdatedAt(updated.toLocalDateTime());
        }
        return t;
    }
}
