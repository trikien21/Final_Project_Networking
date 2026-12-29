package client.ui.admin;

import client.ui.common.FormPanel;
import static client.ui.common.TableUtil.str;

import java.awt.BorderLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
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
            "ID", "ID tài khoản", "ID hóa đơn", "Loại", "Tiêu đề", "Nội dung", "Gửi lúc", "Đã đọc lúc", "Trạng thái"
    };
    private static final String[] TYPES = {
            "INVOICE_ISSUED", "PAYMENT_DUE", "PAYMENT_OVERDUE", "PAYMENT_RECEIVED", "GENERAL"
    };

    private final NotificationController controller;

    private DefaultTableModel tableModel;
    private JTable table;

    private JTextField txtUserId;
    private JTextField txtInvoiceId;
    private JComboBox<String> cboType;
    private JTextField txtTitle;
    private JTextArea txtContent;

    public NotificationPanel(SocketClient socketClient) {
        this.controller = new NotificationController(socketClient);
        initUI();
        AsyncTask.onShow(this, this::loadNotifications);
    }

    private void initUI() {
        setLayout(new BorderLayout(16, 16));
        setBackground(UITheme.BG_LIGHT);

        add(createTableCard(), BorderLayout.CENTER);
        add(createFormCard(), BorderLayout.EAST);
    }

    private JPanel createTableCard() {
        tableModel = TableUtil.createReadOnlyModel(COLUMNS);
        table = new JTable(tableModel);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0) {
                int r = table.convertRowIndexToModel(table.getSelectedRow());
                txtUserId.setText(str(tableModel.getValueAt(r, 1)));
                txtInvoiceId.setText(str(tableModel.getValueAt(r, 2)));
                cboType.setSelectedItem(str(tableModel.getValueAt(r, 3)));
                txtTitle.setText(str(tableModel.getValueAt(r, 4)));
                txtContent.setText(str(tableModel.getValueAt(r, 5)));
            }
        });

        return TableUtil.tableCard(table);
    }

    private JPanel createFormCard() {
        FormPanel card = new FormPanel("Chi tiết thông báo");

        txtUserId = UITheme.createTextField(15);
        txtInvoiceId = UITheme.createTextField(15);
        cboType = UITheme.comboBox(TYPES);
        txtTitle = UITheme.createTextField(15);

        card.addField("ID tài khoản nhận (*)", txtUserId);
        card.addField("ID hóa đơn (có thể để trống)", txtInvoiceId);
        card.addField("Loại thông báo", cboType);
        card.addField("Tiêu đề (*)", txtTitle);
        txtContent = card.addTextArea("Nội dung (*)", 4);

        JButton btnSend = UITheme.createSuccessButton("Gửi thông báo");
        btnSend.addActionListener(e -> handleSend());

        JButton btnClear = UITheme.createSecondaryButton("Làm mới");
        btnClear.addActionListener(e -> clearForm());

        JButton btnReload = UITheme.createSecondaryButton("Tải lại");
        btnReload.addActionListener(e -> loadNotifications());

        card.setActions(btnSend, btnClear, btnReload);

        return card;
    }

    private void loadNotifications() {
        AsyncTask.run(this, () -> controller.getNotifications(false), list -> {
            tableModel.setRowCount(0);
            for (Map<String, Object> n : list) {
                String type = String.valueOf(n.getOrDefault("notificationType", ""));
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

    private void clearForm() {
        table.clearSelection();
        txtUserId.setText("");
        txtInvoiceId.setText("");
        cboType.setSelectedIndex(0);
        txtTitle.setText("");
        txtContent.setText("");
    }
}
