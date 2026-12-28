package server.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import common.enums.PaymentMethod;
import common.enums.PaymentStatus;
import common.model.Payment;

public class PaymentDao {
    private static final String SELECT_PAYMENT =
            "SELECT p.payment_id, p.payment_code, p.invoice_id, p.amount, p.payment_method, "
                    + "p.transaction_reference, p.payment_date, p.status, p.received_by, p.note "
                    + "FROM payments p";

    public List<Payment> findAll(Connection conn) throws SQLException {
        String sql = SELECT_PAYMENT + " ORDER BY p.payment_id DESC";
        List<Payment> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapPayment(rs));
            }
        }
        return list;
    }

    public Payment findById(Connection conn, Long paymentId) throws SQLException {
        String sql = SELECT_PAYMENT + " WHERE p.payment_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, paymentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapPayment(rs) : null;
            }
        }
    }

    public List<Payment> findByInvoiceId(Connection conn, Long invoiceId) throws SQLException {
        String sql = SELECT_PAYMENT + " WHERE p.invoice_id = ? ORDER BY p.payment_id DESC";
        List<Payment> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, invoiceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapPayment(rs));
                }
            }
        }
        return list;
    }

    public List<Payment> findByTenantId(Connection conn, Long tenantId) throws SQLException {
        String sql = SELECT_PAYMENT
                + " INNER JOIN invoices i ON p.invoice_id = i.invoice_id"
                + " INNER JOIN contracts c ON i.contract_id = c.contract_id"
                + " WHERE c.tenant_id = ? ORDER BY p.payment_id DESC";
        List<Payment> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapPayment(rs));
                }
            }
        }
        return list;
    }

    public boolean existsByPaymentCode(Connection conn, String paymentCode) throws SQLException {
        String sql = "SELECT 1 FROM payments WHERE payment_code = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, paymentCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public BigDecimal sumCompletedByInvoiceId(Connection conn, Long invoiceId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount), 0.00) FROM payments WHERE invoice_id = ? AND status = 'COMPLETED'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, invoiceId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            }
        }
    }

    /**
     * Current read (FOR UPDATE) trong transaction de tranh doc stale MVCC snapshot (REPEATABLE READ).
     */
    public BigDecimal sumCompletedByInvoiceIdForUpdate(Connection conn, Long invoiceId) throws SQLException {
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

    public Long insert(Connection conn, Payment p) throws SQLException {
        String sql = "INSERT INTO payments (payment_code, invoice_id, amount, payment_method, "
                + "transaction_reference, payment_date, status, received_by, note) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, p.getPaymentCode());
            ps.setLong(2, p.getInvoiceId());
            ps.setBigDecimal(3, p.getAmount());
            ps.setString(4, p.getPaymentMethod().name());
            if (p.getTransactionReference() != null) {
                ps.setString(5, p.getTransactionReference());
            } else {
                ps.setNull(5, Types.VARCHAR);
            }
            ps.setTimestamp(6, Timestamp.valueOf(p.getPaymentDate()));
            ps.setString(7, p.getStatus().name());
            if (p.getReceivedBy() != null) {
                ps.setLong(8, p.getReceivedBy());
            } else {
                ps.setNull(8, Types.BIGINT);
            }
            if (p.getNote() != null) {
                ps.setString(9, p.getNote());
            } else {
                ps.setNull(9, Types.VARCHAR);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Khong lay duoc payment_id sau khi ghi nhan thanh toan.");
    }

    public int updateStatus(Connection conn, Long paymentId, PaymentStatus status) throws SQLException {
        String sql = "UPDATE payments SET status = ? WHERE payment_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, paymentId);
            return ps.executeUpdate();
        }
    }

    private Payment mapPayment(ResultSet rs) throws SQLException {
        Payment p = new Payment();
        p.setPaymentId(rs.getLong("payment_id"));
        p.setPaymentCode(rs.getString("payment_code"));
        p.setInvoiceId(rs.getLong("invoice_id"));
        p.setAmount(rs.getBigDecimal("amount"));
        p.setPaymentMethod(PaymentMethod.valueOf(rs.getString("payment_method")));
        p.setTransactionReference(rs.getString("transaction_reference"));
        Timestamp pd = rs.getTimestamp("payment_date");
        if (pd != null) {
            p.setPaymentDate(pd.toLocalDateTime());
        }
        p.setStatus(PaymentStatus.valueOf(rs.getString("status")));
        long receivedBy = rs.getLong("received_by");
        p.setReceivedBy(rs.wasNull() ? null : receivedBy);
        p.setNote(rs.getString("note"));
        return p;
    }
}
