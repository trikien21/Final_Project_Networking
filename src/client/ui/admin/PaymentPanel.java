package client.ui.admin;

import client.ui.common.FormPanel;
import static client.ui.common.TableUtil.str;

import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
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
        txtSearch = UITheme.createTextField(15);
        cboFilterStatus = UITheme.comboBox(new String[] { "TAT CA", "COMPLETED", "VOIDED" });
        return TableUtil.searchBar("Tìm giao dịch, hóa đơn", txtSearch, cboFilterStatus,
                this::searchPayments, this::loadPayments);
    }

    private JPanel createTableCard() {
        tableModel = TableUtil.createReadOnlyModel(COLUMNS);
        table = new JTable(tableModel);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillFormFromSelectedRow();
            }
        });

        return TableUtil.tableCard(table);
    }

    private JPanel createFormCard() {
        FormPanel card = new FormPanel("Ghi nhận thanh toán");

        txtPaymentCode = UITheme.createTextField(15);
        txtInvoiceId = UITheme.createTextField(15);
        txtAmount = UITheme.createTextField(15);
        cboMethod = UITheme.comboBox(new String[] { "CASH", "BANK_TRANSFER", "QR" });
        txtReference = UITheme.createTextField(15);

        card.addField("Mã giao dịch (*)", txtPaymentCode);
        card.addField("ID hóa đơn (*)", txtInvoiceId);
        card.addField("Số tiền thu (*)", txtAmount);
        card.addField("Phương thức", cboMethod);
        card.addField("Mã tham chiếu ngân hàng", txtReference);
        txtNote = card.addTextArea("Ghi chú", 3);

        JButton btnPay = UITheme.createSuccessButton("Ghi nhận");
        btnPay.addActionListener(e -> handleRecordPayment(btnPay));

        JButton btnVoid = UITheme.createDangerButton("Hủy giao dịch");
        btnVoid.addActionListener(e -> handleVoidPayment());

        JButton btnClear = UITheme.createSecondaryButton("Làm mới");
        btnClear.addActionListener(e -> clearForm());

        card.setActions(btnPay, btnVoid, btnClear);
        return card;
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
}
