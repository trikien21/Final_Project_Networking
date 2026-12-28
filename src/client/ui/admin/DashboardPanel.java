package client.ui.admin;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import client.controller.DashboardController;
import client.network.SocketClient;
import client.ui.common.AsyncTask;
import client.ui.common.DialogUtil;
import client.ui.common.TableUtil;
import client.ui.common.UITheme;

public class DashboardPanel extends JPanel {
    private static final String[] OVERDUE_COLS = {
        "Mã hóa đơn", "Người thuê", "Điện thoại", "Hạn thanh toán", "Tổng tiền", "Đã thanh toán", "Còn nợ"
    };

    private final DashboardController controller;

    private JLabel lblRoomsValue;
    private JLabel lblRoomsSub;
    private JLabel lblContractsValue;
    private JLabel lblRevenueValue;
    private JLabel lblOverdueValue;
    private DefaultTableModel overdueModel;

    public DashboardPanel(SocketClient socketClient) {
        this.controller = new DashboardController(socketClient);
        initUI();
        AsyncTask.onShow(this, this::loadDashboard);
    }

    private void initUI() {
        setLayout(new BorderLayout(0, 18));
        setBackground(UITheme.BG_LIGHT);

        // Hang 4 the KPI theo chuan UI/UX Pro Max
        JPanel kpiStrip = new JPanel(new GridLayout(1, 4, 16, 0));
        kpiStrip.setBackground(UITheme.BG_LIGHT);

        lblRoomsValue = new JLabel("0");
        lblRoomsSub = new JLabel("Trống: 0  •  Đã thuê: 0");
        kpiStrip.add(createKpiCard("Tổng số phòng", lblRoomsValue, lblRoomsSub, UITheme.PRIMARY));

        lblContractsValue = new JLabel("0");
        kpiStrip.add(createKpiCard("Hợp đồng", lblContractsValue, new JLabel("Đang có hiệu lực"), UITheme.SIDEBAR_BG));

        lblRevenueValue = new JLabel("0 đ");
        kpiStrip.add(createKpiCard("Doanh thu", lblRevenueValue, new JLabel("Các khoản đã thu"), UITheme.SUCCESS));

        lblOverdueValue = new JLabel("0");
        kpiStrip.add(createKpiCard("Hóa đơn quá hạn", lblOverdueValue, new JLabel("Cần nhắc thanh toán"), UITheme.DANGER));

        add(kpiStrip, BorderLayout.NORTH);

        // Bang hoa don qua han con no (Truy van 7.4)
        JPanel tableCard = new JPanel(new BorderLayout(0, 12));
        tableCard.setBackground(UITheme.BG_CARD);
        tableCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)
        ));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(UITheme.BG_CARD);

        JLabel lblTitle = new JLabel("Hóa đơn quá hạn còn nợ");
        lblTitle.setFont(UITheme.FONT_SUBTITLE);
        lblTitle.setForeground(UITheme.TEXT_PRIMARY);
        header.add(lblTitle, BorderLayout.WEST);

        JButton btnRefresh = UITheme.createPrimaryButton("Tải lại");
        btnRefresh.addActionListener(e -> loadDashboard());
        header.add(btnRefresh, BorderLayout.EAST);

        tableCard.add(header, BorderLayout.NORTH);

        overdueModel = TableUtil.createReadOnlyModel(OVERDUE_COLS);
        JTable table = new JTable(overdueModel);
        TableUtil.styleTable(table);
        tableCard.add(new JScrollPane(table), BorderLayout.CENTER);

        add(tableCard, BorderLayout.CENTER);
    }

    private JPanel createKpiCard(String title, JLabel valueLabel, JLabel subLabel, Color accent) {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.setBackground(UITheme.BG_CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, accent),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(UITheme.BORDER),
                        BorderFactory.createEmptyBorder(16, 10, 16, 10)
                )
        ));

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(UITheme.FONT_BOLD);
        lblTitle.setForeground(UITheme.TEXT_MUTED);

        valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 20));
        valueLabel.setForeground(accent);

        subLabel.setFont(UITheme.FONT_BODY);
        subLabel.setForeground(UITheme.TEXT_MUTED);

        card.add(lblTitle, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        card.add(subLabel, BorderLayout.SOUTH);
        return card;
    }

    private void loadDashboard() {
        AsyncTask.run(this, controller::getSummary, summary -> {
            lblRoomsValue.setText(str(summary.getOrDefault("totalRooms", 0)));
            lblRoomsSub.setText("Trống: " + str(summary.getOrDefault("availableRooms", 0))
                    + "  •  Đã thuê: " + str(summary.getOrDefault("occupiedRooms", 0)));
            lblContractsValue.setText(str(summary.getOrDefault("activeContracts", 0)));
            lblRevenueValue.setText(java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("vi-VN"))
                    .format(summary.getOrDefault("totalRevenue", 0)) + " đ");
            lblOverdueValue.setText(str(summary.getOrDefault("overdueCount", 0)));
        }, err -> DialogUtil.showError(this, err.getMessage()));

        AsyncTask.run(this, controller::getOverdueInvoices, this::renderOverdue,
                err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void renderOverdue(List<Map<String, Object>> list) {
        overdueModel.setRowCount(0);
        for (Map<String, Object> row : list) {
            overdueModel.addRow(new Object[]{
                row.get("invoiceCode"),
                row.get("fullName"),
                row.get("phone"),
                row.get("dueDate"),
                row.get("totalAmount"),
                row.get("paidAmount"),
                row.get("remainingAmount")
            });
        }
    }

    private String str(Object val) {
        return val == null ? "0" : String.valueOf(val);
    }
}
