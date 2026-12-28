package server.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import common.enums.InvoiceItemType;
import common.model.InvoiceDetail;

public class InvoiceDetailDao {

    public List<InvoiceDetail> findByInvoiceId(Connection conn, Long invoiceId) throws SQLException {
        String sql = "SELECT invoice_detail_id, invoice_id, item_type, description, quantity, unit, "
                + "unit_price, line_total, reading_id, created_at "
                + "FROM invoice_details WHERE invoice_id = ? ORDER BY invoice_detail_id ASC";
        List<InvoiceDetail> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, invoiceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapDetail(rs));
                }
            }
        }
        return list;
    }

    public void insertAll(Connection conn, Long invoiceId, List<InvoiceDetail> details) throws SQLException {
        String sql = "INSERT INTO invoice_details (invoice_id, item_type, description, quantity, unit, "
                + "unit_price, line_total, reading_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (InvoiceDetail d : details) {
                ps.setLong(1, invoiceId);
                ps.setString(2, d.getItemType().name());
                ps.setString(3, d.getDescription());
                ps.setBigDecimal(4, d.getQuantity());
                if (d.getUnit() != null) {
                    ps.setString(5, d.getUnit());
                } else {
                    ps.setNull(5, Types.VARCHAR);
                }
                ps.setBigDecimal(6, d.getUnitPrice());
                ps.setBigDecimal(7, d.getLineTotal());
                if (d.getReadingId() != null) {
                    ps.setLong(8, d.getReadingId());
                } else {
                    ps.setNull(8, Types.BIGINT);
                }
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private InvoiceDetail mapDetail(ResultSet rs) throws SQLException {
        InvoiceDetail d = new InvoiceDetail();
        d.setInvoiceDetailId(rs.getLong("invoice_detail_id"));
        d.setInvoiceId(rs.getLong("invoice_id"));
        d.setItemType(InvoiceItemType.valueOf(rs.getString("item_type")));
        d.setDescription(rs.getString("description"));
        d.setQuantity(rs.getBigDecimal("quantity"));
        d.setUnit(rs.getString("unit"));
        d.setUnitPrice(rs.getBigDecimal("unit_price"));
        d.setLineTotal(rs.getBigDecimal("line_total"));
        long readingId = rs.getLong("reading_id");
        d.setReadingId(rs.wasNull() ? null : readingId);
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            d.setCreatedAt(created.toLocalDateTime());
        }
        return d;
    }
}
