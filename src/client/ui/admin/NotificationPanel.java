package client.ui.admin;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

import client.controller.NotificationController;
import client.network.SocketClient;
import client.ui.common.AsyncTask;
import client.ui.common.DialogUtil;
import client.ui.common.TableUtil;
import client.ui.common.UITheme;

public class NotificationPanel extends JPanel {
    private static final String[] COLUMNS = {
            "ID", "User ID", "Invoice ID", "Loai", "Tieu de", "Noi dung", "Thoi gian gui", "Da doc luc", "Trang thai"
    };
    private static final String[] TYPES = {
            "INVOICE_ISSUED", "PAYMENT_DUE", "PAYMENT_OVERDUE", "PAYMENT_RECEIVED", "GENERAL"
    };

    private final NotificationController controller;

    private JComboBox<String> cboFilterType;
    private DefaultTableModel tableModel;
    private JTable table;

    private Long selectedId = null;
    private JTextField txtUserId;
    private JTextField txtInvoiceId;
    private JComboBox<String> cboType;
    private JTextField txtTitle;
    private JTextArea txtContent;

    public NotificationPanel(SocketClient socketClient) {
        this.controller = new NotificationController(socketClient);
        initUI();
        loadNotifications();
    }

    private void initUI() {
        setLayout(new BorderLayout(16, 16));
        setBackground(UITheme.BG_LIGHT);

        add(createToolbar(), BorderLayout.NORTH);
        add(createTableCard(), BorderLayout.CENTER);
        add(createFormCard(), BorderLayout.EAST);
    }

    private JPanel createToolbar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        bar.setBackground(UITheme.BG_CARD);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));

        bar.add(UITheme.createLabel("Loai thong bao:"));
        cboFilterType = new JComboBox<>(new String[] {
                "TAT CA", "INVOICE_ISSUED", "PAYMENT_DUE", "PAYMENT_OVERDUE", "PAYMENT_RECEIVED", "GENERAL"
        });
        cboFilterType.setFont(UITheme.FONT_BODY);
        bar.add(cboFilterType);

        JButton btnFilter = UITheme.createPrimaryButton("Loc");
        btnFilter.addActionListener(e -> loadNotifications());
        bar.add(btnFilter);

        JButton btnReload = UITheme.createSecondaryButton("Tai lai");
        btnReload.addActionListener(e -> {
            cboFilterType.setSelectedIndex(0);
            loadNotifications();
        });
        bar.add(btnReload);

        return bar;
    }

    private JPanel createTableCard() {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(UITheme.BG_CARD);
        card.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));

        tableModel = TableUtil.createReadOnlyModel(COLUMNS);
        table = new JTable(tableModel);
        TableUtil.styleTable(table);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0) {
                int r = table.convertRowIndexToModel(table.getSelectedRow());
                Object idObj = tableModel.getValueAt(r, 0);
                selectedId = idObj != null ? Long.valueOf(String.valueOf(idObj)) : null;
                txtUserId.setText(str(tableModel.getValueAt(r, 1)));
                txtInvoiceId.setText(str(tableModel.getValueAt(r, 2)));
                cboType.setSelectedItem(str(tableModel.getValueAt(r, 3)));
                txtTitle.setText(str(tableModel.getValueAt(r, 4)));
                txtContent.setText(str(tableModel.getValueAt(r, 5)));
            }
        });

        card.add(new JScrollPane(table), BorderLayout.CENTER);
        return card;
    }

    private JPanel createFormCard() {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setPreferredSize(new Dimension(330, 0));
        card.setBackground(UITheme.BG_CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)));

        JLabel lblTitle = new JLabel("Gui & Xem chi tiet thong bao");
        lblTitle.setFont(UITheme.FONT_SUBTITLE);
        lblTitle.setForeground(UITheme.TEXT_PRIMARY);
        card.add(lblTitle, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        txtUserId = UITheme.createTextField(15);
        txtInvoiceId = UITheme.createTextField(15);
        cboType = new JComboBox<>(TYPES);
        cboType.setFont(UITheme.FONT_BODY);
        txtTitle = UITheme.createTextField(15);

        txtContent = new JTextArea(4, 15);
        txtContent.setFont(UITheme.FONT_BODY);
        txtContent.setLineWrap(true);
        txtContent.setWrapStyleWord(true);
        JScrollPane contentScroll = new JScrollPane(txtContent);
        contentScroll.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));

        int r = 0;
        r = addField(form, gbc, r, "ID Tai khoan nhan (*)", txtUserId);
        r = addField(form, gbc, r, "ID Hoa don (de trong neu chung)", txtInvoiceId);
        r = addField(form, gbc, r, "Loai thong bao", cboType);
        r = addField(form, gbc, r, "Tieu de (*)", txtTitle);
        addField(form, gbc, r, "Noi dung (*)", contentScroll);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(UITheme.BG_CARD);
        wrapper.add(form, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(wrapper);
        scroll.setBorder(null);
        card.add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(2, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnSend = UITheme.createSuccessButton("Gui thong bao");
        btnSend.addActionListener(e -> handleSend());

        JButton btnRead = UITheme.createPrimaryButton("Danh dau doc");
        btnRead.addActionListener(e -> handleMarkRead());

        JButton btnClear = UITheme.createSecondaryButton("Lam moi");
        btnClear.addActionListener(e -> clearForm());

        JButton btnReload = UITheme.createSecondaryButton("Tai lai");
        btnReload.addActionListener(e -> loadNotifications());

        actions.add(btnSend);
        actions.add(btnRead);
        actions.add(btnClear);
        actions.add(btnReload);
        card.add(actions, BorderLayout.SOUTH);

        return card;
    }

    private int addField(JPanel panel, GridBagConstraints gbc, int row, String label, Component comp) {
        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 3, 0);
        panel.add(UITheme.createLabel(label), gbc);

        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 8, 0);
        panel.add(comp, gbc);
        return row;
    }

    private void loadNotifications() {
        String filterType = String.valueOf(cboFilterType.getSelectedItem());
        AsyncTask.run(this, () -> controller.getNotifications(false), list -> {
            tableModel.setRowCount(0);
            for (Map<String, Object> n : list) {
                String type = String.valueOf(n.getOrDefault("notificationType", ""));
                if (!"TAT CA".equals(filterType) && !filterType.equals(type)) {
                    continue;
                }
                tableModel.addRow(new Object[] {
                        n.get("notificationId"), n.get("userId"), n.get("invoiceId"),
                        type, n.get("title"), n.get("content"),
                        n.get("sentAt"), n.get("readAt"), n.get("status")
                });
            }
        }, err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void handleSend() {
        String err = controller.validate(
                txtUserId.getText(), txtInvoiceId.getText(), txtTitle.getText(), txtContent.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", Long.parseLong(txtUserId.getText().trim()));
        data.put("invoiceId",
                txtInvoiceId.getText().trim().isEmpty() ? null : Long.parseLong(txtInvoiceId.getText().trim()));
        data.put("notificationType", String.valueOf(cboType.getSelectedItem()));
        data.put("title", txtTitle.getText().trim());
        data.put("content", txtContent.getText().trim());

        AsyncTask.run(this, () -> controller.createNotification(data), msg -> {
            DialogUtil.showInfo(this, msg);
            clearForm();
            loadNotifications();
        }, ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void handleMarkRead() {
        if (selectedId == null) {
            DialogUtil.showWarning(this, "Vui long chon thong bao can danh dau da doc.");
            return;
        }
        Long id = selectedId;
        AsyncTask.run(this, () -> controller.markAsRead(id), msg -> {
            DialogUtil.showInfo(this, msg);
            loadNotifications();
        }, ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void clearForm() {
        selectedId = null;
        table.clearSelection();
        txtUserId.setText("");
        txtInvoiceId.setText("");
        cboType.setSelectedIndex(0);
        txtTitle.setText("");
        txtContent.setText("");
    }

    private String str(Object val) {
        return val == null ? "" : String.valueOf(val);
    }
}