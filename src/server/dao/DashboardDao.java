package server.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DashboardDao {

    public Map<String, Object> getSummary(Connection conn) throws SQLException {
        Map<String, Object> summary = new LinkedHashMap<>();

        String roomSql = "SELECT COUNT(*) AS total_rooms, "
                + "COALESCE(SUM(CASE WHEN status = 'AVAILABLE' THEN 1 ELSE 0 END), 0) AS available_rooms, "
                + "COALESCE(SUM(CASE WHEN status = 'OCCUPIED' THEN 1 ELSE 0 END), 0) AS occupied_rooms "
                + "FROM rooms";
        try (PreparedStatement ps = conn.prepareStatement(roomSql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                summary.put("totalRooms", rs.getInt("total_rooms"));
                summary.put("availableRooms", rs.getInt("available_rooms"));
                summary.put("occupiedRooms", rs.getInt("occupied_rooms"));
            }
        }

        String contractSql = "SELECT COUNT(*) FROM contracts WHERE status = 'ACTIVE'";
        try (PreparedStatement ps = conn.prepareStatement(contractSql);
             ResultSet rs = ps.executeQuery()) {
            summary.put("activeContracts", rs.next() ? rs.getInt(1) : 0);
        }

        String revenueSql = "SELECT COALESCE(SUM(amount), 0.00) FROM payments WHERE status = 'COMPLETED'";
        try (PreparedStatement ps = conn.prepareStatement(revenueSql);
             ResultSet rs = ps.executeQuery()) {
            BigDecimal rev = rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            summary.put("totalRevenue", rev != null ? rev : BigDecimal.ZERO);
        }

        String overdueSql = "SELECT COUNT(*) FROM ("
                + "  SELECT i.invoice_id, i.total_amount, "
                + "         COALESCE((SELECT SUM(p.amount) FROM payments p "
                + "                   WHERE p.invoice_id = i.invoice_id AND p.status = 'COMPLETED'), 0.00) AS paid_amount "
                + "  FROM invoices i "
                + "  WHERE i.status IN ('ISSUED', 'PARTIALLY_PAID') AND i.due_date < CURDATE()"
                + ") t WHERE (t.total_amount - t.paid_amount) > 0";
        try (PreparedStatement ps = conn.prepareStatement(overdueSql);
             ResultSet rs = ps.executeQuery()) {
            summary.put("overdueCount", rs.next() ? rs.getInt(1) : 0);
        }

        return summary;
    }

    public List<Map<String, Object>> getOverdueInvoices(Connection conn) throws SQLException {
        String sql = "SELECT * FROM ("
                + "  SELECT i.invoice_code, t.full_name, t.phone, i.due_date, i.total_amount, "
                + "         COALESCE((SELECT SUM(p.amount) FROM payments p "
                + "                   WHERE p.invoice_id = i.invoice_id AND p.status = 'COMPLETED'), 0.00) AS paid_amount "
                + "  FROM invoices i "
                + "  INNER JOIN contracts c ON i.contract_id = c.contract_id "
                + "  INNER JOIN tenants t ON c.tenant_id = t.tenant_id "
                + "  WHERE i.status IN ('ISSUED', 'PARTIALLY_PAID') AND i.due_date < CURDATE()"
                + ") x WHERE (x.total_amount - x.paid_amount) > 0 "
                + "ORDER BY x.due_date ASC";

        List<Map<String, Object>> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                BigDecimal total = rs.getBigDecimal("total_amount");
                BigDecimal paid = rs.getBigDecimal("paid_amount");
                BigDecimal remaining = total.subtract(paid);
                Date dueDate = rs.getDate("due_date");

                Map<String, Object> row = new LinkedHashMap<>();
                row.put("invoiceCode", rs.getString("invoice_code"));
                row.put("fullName", rs.getString("full_name"));
                row.put("phone", rs.getString("phone"));
                row.put("dueDate", dueDate != null ? dueDate.toLocalDate().toString() : null);
                row.put("totalAmount", total);
                row.put("paidAmount", paid);
                row.put("remainingAmount", remaining);
                list.add(row);
            }
        }
        return list;
    }
}
