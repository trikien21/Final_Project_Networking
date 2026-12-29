package client.ui.common;

import client.Vietnamese;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.Color;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.Dimension;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;

public final class TableUtil {
    private TableUtil() {
    }

    public static DefaultTableModel createReadOnlyModel(String[] columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    public static void styleTable(JTable table) {
        table.setFont(UITheme.FONT_BODY);
        table.setRowHeight(32);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setGridColor(UITheme.BORDER);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);
        table.setSelectionBackground(new Color(219, 234, 254));
        table.setSelectionForeground(UITheme.TEXT_PRIMARY);

        JTableHeader header = table.getTableHeader();
        header.setFont(UITheme.FONT_BOLD);
        header.setBackground(UITheme.BG_LIGHT);
        header.setForeground(UITheme.TEXT_PRIMARY);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 36));
        header.setReorderingAllowed(false);

        // Không đổi tên người thuê, ghi chú hay mã do người dùng nhập.
        DefaultTableCellRenderer labelRenderer = new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                super.setValue(Vietnamese.label(value));
            }
        };
        for (int i = 0; i < table.getColumnCount(); i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            String name = table.getColumnName(i);
            int width = header.getFontMetrics(UITheme.FONT_BOLD).stringWidth(name) + 30;
            switch (name) {
                case "Trạng thái", "Vai trò", "Phương thức", "Khoản thu", "Loại", "Loại dịch vụ" -> {
                    column.setCellRenderer(labelRenderer);
                    width = name.equals("Loại") ? 165 : 140;
                }
                case "ID" -> width = 48;
                case "Ghi chú", "Nội dung", "Mô tả", "Điều khoản", "Tiêu đề", "Diễn giải", "Email", "Địa chỉ" -> width = 220;
                case "Ngày tạo", "Thời gian", "Gửi lúc", "Đã đọc lúc" -> width = 175;
                case "Mã hóa đơn", "Mã giao dịch", "Mã hợp đồng", "Họ và tên", "Người thuê" -> width = 155;
                default -> width = Math.max(width, 100);
            }
            column.setPreferredWidth(width);
        }
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
    }

    public static String str(Object value) {
        return value == null ? "" : value.toString();
    }

    public static JPanel tableCard(JTable table) {
        styleTable(table);
        JPanel card = new JPanel(new BorderLayout());
        card.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        return card;
    }

    public static JPanel searchBar(String label, JTextField keyword, JComboBox<String> status,
                                   Runnable search, Runnable reload) {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        bar.setBackground(UITheme.BG_CARD);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(12, 6, 12, 6)));
        bar.add(UITheme.createLabel(label));
        bar.add(keyword);
        bar.add(UITheme.createLabel("Trạng thái"));
        bar.add(status);

        JButton find = UITheme.createPrimaryButton("Tìm");
        find.addActionListener(e -> search.run());
        keyword.addActionListener(e -> search.run());
        bar.add(find);

        JButton refresh = UITheme.createSecondaryButton("Tải lại");
        refresh.addActionListener(e -> {
            keyword.setText("");
            status.setSelectedIndex(0);
            reload.run();
        });
        bar.add(refresh);
        return bar;
    }
}
