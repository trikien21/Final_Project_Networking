package client.ui.admin;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.math.BigDecimal;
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

import client.controller.PaymentController;
import client.network.SocketClient;
import client.ui.common.AsyncTask;
import client.ui.common.DialogUtil;
import client.ui.common.TableUtil;
import client.ui.common.UITheme;

public class PaymentPanel extends JPanel {
    private static final String[] COLUMNS = {
            "ID", "Mã giao dịch", "ID hóa đơn", "Số tiền", "Phương thức", "Mã tham chiếu", "Thời gian", "Trạng thái", "Ghi chú"
    };

    private final PaymentController controller;

    private JTextField txtSearch;
    private JComboBox<String> cboFilterStatus;
    private DefaultTableModel tableModel;
    private JTable table;

    private Long selectedPaymentId = null;
    private JTextField txtPaymentCode;
    private JTextField txtInvoiceId;
    private JTextField txtAmount;
    private JComboBox<String> cboMethod;
    private JTextField txtReference;
    private JTextArea txtNote;

    public PaymentPanel(SocketClient socketClient) {
        this.controller = new PaymentController(socketClient);
        initUI();
        AsyncTask.onShow(this, this::loadPayments);
    }

    private void initUI() {
        setLayout(new BorderLayout(16, 16));
        setBackground(UITheme.BG_LIGHT);

        add(createToolbar(), BorderLayout.NORTH);
        add(createTableCard(), BorderLayout.CENTER);
        add(createFormCard(), BorderLayout.EAST);
    }

    private JPanel createToolbar() {
        JPanel bar = new JPanel(new BorderLayout(10, 0));
        bar.setBackground(UITheme.BG_CARD);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setBackground(UITheme.BG_CARD);

        left.add(UITheme.createLabel("Tìm giao dịch, hóa đơn"));
        txtSearch = UITheme.createTextField(16);
        left.add(txtSearch);

        left.add(UITheme.createLabel("Trạng thái"));
        cboFilterStatus = UITheme.comboBox(new String[] { "TAT CA", "COMPLETED", "VOIDED" });
        left.add(cboFilterStatus);

        JButton btnSearch = UITheme.createPrimaryButton("Tìm");
        btnSearch.addActionListener(e -> searchPayments());
        left.add(btnSearch);

        JButton btnRefresh = UITheme.createSecondaryButton("Tải lại");
        btnRefresh.addActionListener(e -> {
            txtSearch.setText("");
            cboFilterStatus.setSelectedIndex(0);
            loadPayments();
        });
        left.add(btnRefresh);

        bar.add(left, BorderLayout.WEST);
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
            if (!e.getValueIsAdjusting()) {
                fillFormFromSelectedRow();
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

        JLabel lblTitle = new JLabel("Ghi nhận thanh toán");
        lblTitle.setFont(UITheme.FONT_SUBTITLE);
        lblTitle.setForeground(UITheme.TEXT_PRIMARY);
        card.add(lblTitle, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        txtPaymentCode = UITheme.createTextField(15);
        txtInvoiceId = UITheme.createTextField(15);
        txtAmount = UITheme.createTextField(15);
        cboMethod = UITheme.comboBox(new String[] { "CASH", "BANK_TRANSFER", "QR" });
        txtReference = UITheme.createTextField(15);

        txtNote = new JTextArea(3, 15);
        txtNote.setFont(UITheme.FONT_BODY);
        txtNote.setLineWrap(true);
        txtNote.setWrapStyleWord(true);
        JScrollPane noteScroll = new JScrollPane(txtNote);
        noteScroll.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));

        int r = 0;
        r = addField(form, gbc, r, "Mã giao dịch (*)", txtPaymentCode);
        r = addField(form, gbc, r, "ID hóa đơn (*)", txtInvoiceId);
        r = addField(form, gbc, r, "Số tiền thu (*)", txtAmount);
        r = addField(form, gbc, r, "Phương thức", cboMethod);
        r = addField(form, gbc, r, "Mã tham chiếu ngân hàng", txtReference);
        addField(form, gbc, r, "Ghi chú", noteScroll);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(UITheme.BG_CARD);
        wrapper.add(form, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(wrapper);
        scroll.setBorder(null);
        card.add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(2, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnPay = UITheme.createSuccessButton("Ghi nhận");
        btnPay.addActionListener(e -> handleRecordPayment(btnPay));

        JButton btnVoid = UITheme.createDangerButton("Hủy giao dịch");
        btnVoid.addActionListener(e -> handleVoidPayment());

        JButton btnClear = UITheme.createSecondaryButton("Làm mới");
        btnClear.addActionListener(e -> clearForm());

        JButton btnReload = UITheme.createPrimaryButton("Tải lại");
        btnReload.addActionListener(e -> loadPayments());

        actions.add(btnPay);
        actions.add(btnVoid);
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

    private void loadPayments() {
        AsyncTask.run(
                this,
                controller::getAllPayments,
                this::renderTable,
                err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void searchPayments() {
        String kw = txtSearch.getText();
        String st = String.valueOf(cboFilterStatus.getSelectedItem());
        AsyncTask.run(
                this,
                () -> controller.searchPayments(kw, st),
                this::renderTable,
                err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void renderTable(List<Map<String, Object>> list) {
        tableModel.setRowCount(0);
        for (Map<String, Object> p : list) {
            tableModel.addRow(new Object[] {
                    p.get("paymentId"),
                    p.get("paymentCode"),
                    p.get("invoiceId"),
                    p.get("amount"),
                    p.get("paymentMethod"),
                    p.get("transactionReference"),
                    p.get("paymentDate"),
                    p.get("status"),
                    p.get("note")
            });
        }
    }

    private void fillFormFromSelectedRow() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return;
        }
        int r = table.convertRowIndexToModel(viewRow);
        Object idObj = tableModel.getValueAt(r, 0);
        selectedPaymentId = idObj != null ? Long.valueOf(String.valueOf(idObj)) : null;

        txtPaymentCode.setText(str(tableModel.getValueAt(r, 1)));
        txtInvoiceId.setText(str(tableModel.getValueAt(r, 2)));
        txtAmount.setText(str(tableModel.getValueAt(r, 3)));
        cboMethod.setSelectedItem(str(tableModel.getValueAt(r, 4)));
        txtReference.setText(str(tableModel.getValueAt(r, 5)));
        txtNote.setText(str(tableModel.getValueAt(r, 8)));
    }

    private void handleRecordPayment(JButton btnPay) {
        String err = controller.validate(
                txtPaymentCode.getText(), txtInvoiceId.getText(), txtAmount.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("paymentCode", txtPaymentCode.getText().trim());
        data.put("invoiceId", Long.parseLong(txtInvoiceId.getText().trim()));
        data.put("amount", new BigDecimal(txtAmount.getText().trim()));
        data.put("paymentMethod", String.valueOf(cboMethod.getSelectedItem()));
        data.put("transactionReference",
                txtReference.getText().trim().isEmpty() ? null : txtReference.getText().trim());
        data.put("note", txtNote.getText().trim());

        btnPay.setEnabled(false);
        AsyncTask.run(this, () -> controller.recordPayment(data), msg -> {
            btnPay.setEnabled(true);
            DialogUtil.showInfo(this, msg);
            clearForm();
            loadPayments();
        }, ex -> {
            btnPay.setEnabled(true);
            DialogUtil.showError(this, ex.getMessage() + "\nKiểm tra lịch sử trước khi thu lại.");
        });
    }

    private void handleVoidPayment() {
        if (selectedPaymentId == null) {
            DialogUtil.showWarning(this, "Chọn giao dịch cần hủy.");
            return;
        }
        if (!DialogUtil.confirm(this, "Bạn muốn hủy giao dịch " + txtPaymentCode.getText() + "?")) {
            return;
        }
        Long id = selectedPaymentId;
        AsyncTask.run(this, () -> controller.voidPayment(id), msg -> {
            DialogUtil.showInfo(this, msg);
            clearForm();
            loadPayments();
        }, ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void clearForm() {
        selectedPaymentId = null;
        table.clearSelection();
        txtPaymentCode.setText("");
        txtInvoiceId.setText("");
        txtAmount.setText("");
        cboMethod.setSelectedIndex(0);
        txtReference.setText("");
        txtNote.setText("");
    }

    private String str(Object val) {
        return val == null ? "" : String.valueOf(val);
    }
}
