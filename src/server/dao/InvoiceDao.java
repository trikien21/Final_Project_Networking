package server.dao;

import java.math.BigDecimal;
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

import common.enums.InvoiceStatus;
import common.model.Invoice;

public class InvoiceDao {
    private static final String SELECT_INVOICE =
            "SELECT i.invoice_id, i.invoice_code, i.contract_id, i.billing_month, i.issued_date, i.due_date, "
                    + "i.total_amount, i.status, i.notes, i.created_by, i.created_at, i.updated_at, "
                    + "COALESCE((SELECT SUM(p.amount) FROM payments p "
                    + "          WHERE p.invoice_id = i.invoice_id AND p.status = 'COMPLETED'), 0.00) AS paid_amount "
                    + "FROM invoices i";

    public List<Invoice> findAll(Connection conn) throws SQLException {
        String sql = SELECT_INVOICE + " ORDER BY i.invoice_id DESC";
        List<Invoice> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapInvoice(rs));
            }
        }
        return list;
    }

    public Invoice findById(Connection conn, Long invoiceId) throws SQLException {
        String sql = SELECT_INVOICE + " WHERE i.invoice_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, invoiceId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapInvoice(rs) : null;
            }
        }
    }

    /**
     * Khoa dong hoa don trong transaction (FOR UPDATE) de chong race condition khi thanh toan/huy song song.
     */
    public Invoice findByIdForUpdate(Connection conn, Long invoiceId) throws SQLException {
        String sql = "SELECT invoice_id, invoice_code, contract_id, billing_month, issued_date, due_date, "
                + "total_amount, status, notes, created_by, created_at, updated_at "
                + "FROM invoices WHERE invoice_id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, invoiceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Invoice inv = mapInvoiceBase(rs);
                BigDecimal paid = sumCompletedPayments(conn, invoiceId);
                inv.setPaidAmount(paid);
                inv.setRemainingAmount(inv.getTotalAmount().subtract(paid));
                return inv;
            }
        }
    }

    public List<Invoice> findByTenantId(Connection conn, Long tenantId) throws SQLException {
        String sql = SELECT_INVOICE
                + " INNER JOIN contracts c ON i.contract_id = c.contract_id"
                + " WHERE c.tenant_id = ? ORDER BY i.invoice_id DESC";
        List<Invoice> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapInvoice(rs));
                }
            }
        }
        return list;
    }

    public Long findTenantIdByInvoiceId(Connection conn, Long invoiceId) throws SQLException {
        String sql = "SELECT c.tenant_id FROM invoices i "
                + "INNER JOIN contracts c ON i.contract_id = c.contract_id "
                + "WHERE i.invoice_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, invoiceId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("tenant_id") : null;
            }
        }
    }

    public Long findTenantUserIdByContractId(Connection conn, Long contractId) throws SQLException {
        String sql = "SELECT u.user_id FROM contracts c "
                + "INNER JOIN users u ON u.tenant_id = c.tenant_id AND u.role = 'TENANT' "
                + "WHERE c.contract_id = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, contractId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("user_id") : null;
            }
        }
    }

    public Long findTenantUserIdByInvoiceId(Connection conn, Long invoiceId) throws SQLException {
        String sql = "SELECT u.user_id FROM invoices i "
                + "INNER JOIN contracts c ON i.contract_id = c.contract_id "
                + "INNER JOIN users u ON u.tenant_id = c.tenant_id AND u.role = 'TENANT' "
                + "WHERE i.invoice_id = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, invoiceId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("user_id") : null;
            }
        }
    }

    public boolean existsByInvoiceCode(Connection conn, String code) throws SQLException {
        String sql = "SELECT 1 FROM invoices WHERE invoice_code = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existsByContractAndBillingMonth(Connection conn, Long contractId, LocalDate billingMonth)
            throws SQLException {
        String sql = "SELECT 1 FROM invoices WHERE contract_id = ? AND billing_month = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, contractId);
            ps.setDate(2, Date.valueOf(billingMonth));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Long insert(Connection conn, Invoice inv) throws SQLException {
        String sql = "INSERT INTO invoices (invoice_code, contract_id, billing_month, issued_date, due_date, "
                + "total_amount, status, notes, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, inv.getInvoiceCode());
            ps.setLong(2, inv.getContractId());
            ps.setDate(3, Date.valueOf(inv.getBillingMonth()));
            if (inv.getIssuedDate() != null) {
                ps.setDate(4, Date.valueOf(inv.getIssuedDate()));
            } else {
                ps.setNull(4, Types.DATE);
            }
            ps.setDate(5, Date.valueOf(inv.getDueDate()));
            ps.setBigDecimal(6, inv.getTotalAmount());
            ps.setString(7, inv.getStatus().name());
            if (inv.getNotes() != null) {
                ps.setString(8, inv.getNotes());
            } else {
                ps.setNull(8, Types.VARCHAR);
            }
            if (inv.getCreatedBy() != null) {
                ps.setLong(9, inv.getCreatedBy());
            } else {
                ps.setNull(9, Types.BIGINT);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Khong lay duoc invoice_id sau khi lap hoa don.");
    }

    public int updateStatusAndIssuedDate(Connection conn, Long invoiceId, InvoiceStatus status, LocalDate issuedDate)
            throws SQLException {
        String sql = "UPDATE invoices SET status = ?, issued_date = ? WHERE invoice_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            if (issuedDate != null) {
                ps.setDate(2, Date.valueOf(issuedDate));
            } else {
                ps.setNull(2, Types.DATE);
            }
            ps.setLong(3, invoiceId);
            return ps.executeUpdate();
        }
    }

    public int updateStatus(Connection conn, Long invoiceId, InvoiceStatus status) throws SQLException {
        String sql = "UPDATE invoices SET status = ? WHERE invoice_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, invoiceId);
            return ps.executeUpdate();
        }
    }

    private BigDecimal sumCompletedPayments(Connection conn, Long invoiceId) throws SQLException {
        String sql = "SELECT amount FROM payments WHERE invoice_id = ? AND status = 'COMPLETED' FOR UPDATE";
        BigDecimal total = BigDecimal.ZERO;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, invoiceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    total = total.add(rs.getBigDecimal("amount"));
                }
            }
        }
        return total;
    }

    private Invoice mapInvoice(ResultSet rs) throws SQLException {
        Invoice inv = mapInvoiceBase(rs);
        BigDecimal paid = rs.getBigDecimal("paid_amount");
        if (paid == null) {
            paid = BigDecimal.ZERO;
        }
        inv.setPaidAmount(paid);
        inv.setRemainingAmount(inv.getTotalAmount().subtract(paid));
        return inv;
    }

    private Invoice mapInvoiceBase(ResultSet rs) throws SQLException {
        Invoice inv = new Invoice();
        inv.setInvoiceId(rs.getLong("invoice_id"));
        inv.setInvoiceCode(rs.getString("invoice_code"));
        inv.setContractId(rs.getLong("contract_id"));
        inv.setBillingMonth(rs.getDate("billing_month").toLocalDate());
        Date issued = rs.getDate("issued_date");
        if (issued != null) {
            inv.setIssuedDate(issued.toLocalDate());
        }
        inv.setDueDate(rs.getDate("due_date").toLocalDate());
        inv.setTotalAmount(rs.getBigDecimal("total_amount"));
        inv.setStatus(InvoiceStatus.valueOf(rs.getString("status")));
        inv.setNotes(rs.getString("notes"));
        long createdBy = rs.getLong("created_by");
        inv.setCreatedBy(rs.wasNull() ? null : createdBy);
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            inv.setCreatedAt(created.toLocalDateTime());
        }
        Timestamp updated = rs.getTimestamp("updated_at");
        if (updated != null) {
            inv.setUpdatedAt(updated.toLocalDateTime());
        }
        return inv;
    }
}
