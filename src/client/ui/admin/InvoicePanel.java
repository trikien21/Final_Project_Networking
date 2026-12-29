package client.ui.admin;

import client.ui.common.FormPanel;
import static client.ui.common.TableUtil.str;

import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

import client.controller.InvoiceController;
import client.network.SocketClient;
import client.ui.common.AsyncTask;
import client.ui.common.DialogUtil;
import client.ui.common.TableUtil;
import client.ui.common.UITheme;

public class InvoicePanel extends JPanel {
    private static final String[] INVOICE_COLS = {
        "ID", "Mã hóa đơn", "ID hợp đồng", "Kỳ hóa đơn", "Ngày phát hành", "Hạn trả",
        "Tổng tiền", "Đã trả", "Còn lại", "Trạng thái", "Ghi chú"
    };
    private static final String[] DETAIL_COLS = {
        "Khoản thu", "Diễn giải", "Số lượng", "Đơn vị", "Đơn giá", "Thành tiền"
    };

    private final InvoiceController controller;
    private List<Map<String, Object>> charges;
    private JButton btnLoad;

    private JTextField txtSearch;
    private JComboBox<String> cboFilterStatus;
    private DefaultTableModel invoiceModel;
    private JTable invoiceTable;
    private DefaultTableModel detailModel;

    private Long selectedInvoiceId = null;
    private JTextField txtInvoiceCode;
    private JTextField txtContractId;
    private JTextField txtBillingMonth;
    private JTextField txtIssuedDate;
    private JTextField txtDueDate;
    private JTextField txtRentAmount;
    private JTextField txtElectricityAmount;
    private JTextField txtWaterAmount;
    private JTextField txtServiceAmount;
    private JTextField txtNotes;

    public InvoicePanel(SocketClient socketClient) {
        this.controller = new InvoiceController(socketClient);
        initUI();
        AsyncTask.onShow(this, this::loadInvoices);
    }

    private void initUI() {
        setLayout(new BorderLayout(16, 16));
        setBackground(UITheme.BG_LIGHT);

        add(createToolbar(), BorderLayout.NORTH);
        add(createTablesArea(), BorderLayout.CENTER);
        add(createFormCard(), BorderLayout.EAST);
    }

    private JPanel createToolbar() {
        txtSearch = UITheme.createTextField(15);
        cboFilterStatus = UITheme.comboBox(new String[]{
            "TAT CA", "DRAFT", "ISSUED", "PARTIALLY_PAID", "PAID", "CANCELLED"
        });
        return TableUtil.searchBar("Tìm mã, hợp đồng, kỳ", txtSearch, cboFilterStatus,
                this::searchInvoices, this::loadInvoices);
    }

    private JSplitPane createTablesArea() {
        // Chọn hóa đơn ở bảng trên để xem từng khoản thu ở bảng dưới.
        JPanel topCard = new JPanel(new BorderLayout());
        topCard.setBackground(UITheme.BG_CARD);
        topCard.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));

        invoiceModel = TableUtil.createReadOnlyModel(INVOICE_COLS);
        invoiceTable = new JTable(invoiceModel);
        TableUtil.styleTable(invoiceTable);

        invoiceTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                handleInvoiceSelected();
            }
        });
        topCard.add(new JScrollPane(invoiceTable), BorderLayout.CENTER);

        JPanel bottomCard = new JPanel(new BorderLayout(0, 6));
        bottomCard.setBackground(UITheme.BG_CARD);
        bottomCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JLabel lblDetail = new JLabel("Chi tiết hóa đơn đang chọn");
        lblDetail.setFont(UITheme.FONT_BOLD);
        lblDetail.setForeground(UITheme.TEXT_PRIMARY);
        bottomCard.add(lblDetail, BorderLayout.NORTH);

        detailModel = TableUtil.createReadOnlyModel(DETAIL_COLS);
        JTable detailTable = new JTable(detailModel);
        TableUtil.styleTable(detailTable);
        bottomCard.add(new JScrollPane(detailTable), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topCard, bottomCard);
        split.setResizeWeight(0.62);
        split.setDividerSize(8);
        split.setBorder(null);
        return split;
    }

    private JPanel createFormCard() {
        FormPanel card = new FormPanel("Lập hóa đơn");

        txtInvoiceCode = UITheme.createTextField(15);
        txtContractId = UITheme.createTextField(15);
        txtBillingMonth = UITheme.createTextField(15);
        LocalDate today = LocalDate.now();
        txtBillingMonth.setText(today.withDayOfMonth(1).toString());
        txtIssuedDate = UITheme.createTextField(15);
        txtIssuedDate.setEditable(false);
        txtDueDate = UITheme.createTextField(15);
        txtDueDate.setToolTipText("Lấy tiền phòng để điền hạn theo hợp đồng, hoặc nhập tay.");
        txtRentAmount = UITheme.createTextField(15);
        txtElectricityAmount = UITheme.createTextField(15);
        txtWaterAmount = UITheme.createTextField(15);
        txtServiceAmount = UITheme.createTextField(15);
        txtNotes = UITheme.createTextField(15);

        card.addField("Mã hóa đơn (*)", txtInvoiceCode);
        card.addField("ID hợp đồng (*)", txtContractId);
        card.addField("Kỳ hóa đơn (yyyy-MM-01) (*)", txtBillingMonth);
        btnLoad = UITheme.createSecondaryButton("Lấy tiền phòng và điện nước");
        btnLoad.addActionListener(e -> loadCharges());
        card.addRow(btnLoad);
        card.addField("Ngày phát hành (yyyy-MM-dd)", txtIssuedDate);
        card.addField("Hạn thanh toán (yyyy-MM-dd) (*)", txtDueDate);
        card.addField("Tiền phòng", txtRentAmount);
        card.addField("Tiền điện", txtElectricityAmount);
        card.addField("Tiền nước", txtWaterAmount);
        card.addField("Phí dịch vụ khác", txtServiceAmount);
        card.addField("Ghi chú", txtNotes);

        JButton btnCreate = UITheme.createSuccessButton("Lưu nháp");
        btnCreate.addActionListener(e -> handleCreate());

        JButton btnIssue = UITheme.createPrimaryButton("Phát hành");
        btnIssue.addActionListener(e -> handleChangeStatus("ISSUE_INVOICE", "phát hành"));

        JButton btnCancel = UITheme.createDangerButton("Hủy hóa đơn");
        btnCancel.addActionListener(e -> handleChangeStatus("CANCEL_INVOICE", "hủy"));

        JButton btnClear = UITheme.createSecondaryButton("Làm mới");
        btnClear.addActionListener(e -> clearForm());

        card.setActions(btnCreate, btnIssue, btnCancel, btnClear);
        return card;
    }

    private void loadInvoices() {
        AsyncTask.run(
                this,
                controller::getAllInvoices,
                this::renderInvoices,
                err -> DialogUtil.showError(this, err.getMessage())
        );
    }

    private void searchInvoices() {
        String kw = txtSearch.getText();
        String st = String.valueOf(cboFilterStatus.getSelectedItem());
        AsyncTask.run(
                this,
                () -> controller.searchInvoices(kw, st),
                this::renderInvoices,
                err -> DialogUtil.showError(this, err.getMessage())
        );
    }

    private void renderInvoices(List<Map<String, Object>> list) {
        selectedInvoiceId = null;
        invoiceModel.setRowCount(0);
        detailModel.setRowCount(0);
        for (Map<String, Object> inv : list) {
            BigDecimal total = InvoiceController.toBigDecimal(inv.get("totalAmount"));
            BigDecimal paid = InvoiceController.toBigDecimal(inv.get("paidAmount"));
            Object remObj = inv.get("remainingAmount");
            BigDecimal remaining = remObj != null ? InvoiceController.toBigDecimal(remObj) : total.subtract(paid);

            invoiceModel.addRow(new Object[]{
                inv.get("invoiceId"),
                inv.get("invoiceCode"),
                inv.get("contractId"),
                inv.get("billingMonth"),
                "DRAFT".equals(inv.get("status")) ? null : inv.get("issuedDate"),
                inv.get("dueDate"),
                total,
                paid,
                remaining,
                inv.get("status"),
                inv.get("notes")
            });
        }
    }

    private void handleInvoiceSelected() {
        int viewRow = invoiceTable.getSelectedRow();
        if (viewRow < 0) {
            return;
        }
        int r = invoiceTable.convertRowIndexToModel(viewRow);
        resetCharges();
        Object idObj = invoiceModel.getValueAt(r, 0);
        selectedInvoiceId = idObj != null ? Long.valueOf(String.valueOf(idObj)) : null;

        txtInvoiceCode.setText(str(invoiceModel.getValueAt(r, 1)));
        txtContractId.setText(str(invoiceModel.getValueAt(r, 2)));
        txtBillingMonth.setText(str(invoiceModel.getValueAt(r, 3)));
        txtIssuedDate.setText(str(invoiceModel.getValueAt(r, 4)));
        txtDueDate.setText(str(invoiceModel.getValueAt(r, 5)));
        txtNotes.setText(str(invoiceModel.getValueAt(r, 10)));

        if (selectedInvoiceId != null) {
            Long invId = selectedInvoiceId;
            AsyncTask.run(this, () -> controller.getInvoiceDetails(invId), details -> {
                if (!invId.equals(selectedInvoiceId)) return;
                detailModel.setRowCount(0);
                for (Map<String, Object> d : details) {
                    detailModel.addRow(new Object[]{
                        d.get("itemType"), d.get("description"), d.get("quantity"),
                        d.get("unit"), d.get("unitPrice"), d.get("lineTotal")
                    });
                }
            }, err -> DialogUtil.showError(this, err.getMessage()));
        }
    }

    private void resetCharges() {
        charges = null;
        txtContractId.setEditable(true);
        txtBillingMonth.setEditable(true);
        for (JTextField field : new JTextField[]{txtRentAmount, txtElectricityAmount, txtWaterAmount}) {
            field.setEditable(true);
            field.setText("");
        }
    }

    private void loadCharges() {
        String id = txtContractId.getText().trim();
        String month = txtBillingMonth.getText().trim();
        long contractId;
        try {
            contractId = Long.parseLong(id);
            if (contractId <= 0 || LocalDate.parse(month).getDayOfMonth() != 1) {
                throw new IllegalArgumentException();
            }
        } catch (RuntimeException ex) {
            DialogUtil.showWarning(this, "Nhập ID hợp đồng và kỳ dạng yyyy-MM-01.");
            return;
        }
        btnLoad.setEnabled(false);
        AsyncTask.run(this, () -> controller.loadCharges(contractId, month), result -> {
            btnLoad.setEnabled(true);
            if (!id.equals(txtContractId.getText().trim()) || !month.equals(txtBillingMonth.getText().trim())) return;
            // Giữ đúng hợp đồng và kỳ đã lấy chỉ số, tránh tính tiền nhầm phòng.
            charges = result.items();
            txtDueDate.setText(result.dueDate().toString());
            txtContractId.setEditable(false);
            txtBillingMonth.setEditable(false);
            txtRentAmount.setText(totalFor("RENT"));
            txtElectricityAmount.setText(totalFor("ELECTRICITY"));
            txtWaterAmount.setText(totalFor("WATER"));
            txtRentAmount.setEditable(false);
            txtElectricityAmount.setEditable(false);
            txtWaterAmount.setEditable(false);
            DialogUtil.showInfo(this, "Đã lấy tiền phòng và " + (charges.size() - 1)
                    + " khoản điện nước. Kiểm tra số tiền trước khi lập.\nBấm Làm mới để nhập tay.");
        }, ex -> {
            btnLoad.setEnabled(true);
            DialogUtil.showError(this, ex.getMessage());
        });
    }

    private String totalFor(String type) {
        BigDecimal total = BigDecimal.ZERO;
        for (Map<String, Object> item : charges) {
            if (type.equals(item.get("itemType"))) total = total.add((BigDecimal) item.get("lineTotal"));
        }
        return total.toPlainString();
    }

    private void handleCreate() {
        if (!btnLoad.isEnabled()) return;
        String err = controller.validate(
                txtInvoiceCode.getText(), txtContractId.getText(), txtBillingMonth.getText(),
                txtIssuedDate.getText(), txtDueDate.getText(),
                txtRentAmount.getText(), txtElectricityAmount.getText(),
                txtWaterAmount.getText(), txtServiceAmount.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }

        List<Map<String, Object>> details = new ArrayList<>();
        if (charges != null) {
            details.addAll(charges);
        } else {
            addDetailIfPositive(details, "RENT", "Tiền phòng kỳ " + txtBillingMonth.getText().trim(), "tháng", txtRentAmount.getText());
            addDetailIfPositive(details, "ELECTRICITY", "Tiền điện kỳ " + txtBillingMonth.getText().trim(), "kỳ", txtElectricityAmount.getText());
            addDetailIfPositive(details, "WATER", "Tiền nước kỳ " + txtBillingMonth.getText().trim(), "kỳ", txtWaterAmount.getText());
        }
        addDetailIfPositive(details, "SERVICE", "Phí dịch vụ khác", "tháng", txtServiceAmount.getText());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("invoiceCode", txtInvoiceCode.getText().trim());
        data.put("contractId", Long.parseLong(txtContractId.getText().trim()));
        data.put("billingMonth", txtBillingMonth.getText().trim());
        data.put("issuedDate", null);
        data.put("dueDate", txtDueDate.getText().trim());
        data.put("status", "DRAFT");
        data.put("notes", txtNotes.getText().trim());
        data.put("details", details);

        AsyncTask.run(this, () -> controller.createInvoice(data), msg -> {
            DialogUtil.showInfo(this, msg);
            clearForm();
            loadInvoices();
        }, ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void addDetailIfPositive(
            List<Map<String, Object>> details, String type, String desc, String unit, String amountStr) {
        if (amountStr != null && !amountStr.trim().isEmpty()) {
            BigDecimal amount = new BigDecimal(amountStr.trim());
            if (amount.compareTo(BigDecimal.ZERO) > 0) {
                details.add(InvoiceController.makeDetail(type, desc, "1", unit, amount.toPlainString()));
            }
        }
    }

    private void handleChangeStatus(String action, String label) {
        if (selectedInvoiceId == null || invoiceTable.getSelectedRow() < 0) {
            DialogUtil.showWarning(this, "Chọn một hóa đơn trong bảng.");
            return;
        }
        int row = invoiceTable.convertRowIndexToModel(invoiceTable.getSelectedRow());
        String dueDate = txtDueDate.getText().trim();
        String code = str(invoiceModel.getValueAt(row, 1));
        String note = "";
        if ("ISSUE_INVOICE".equals(action)) {
            if (!"DRAFT".equals(invoiceModel.getValueAt(row, 9))) {
                DialogUtil.showWarning(this, "Chỉ có thể phát hành hóa đơn nháp.");
                return;
            }
            note = "\nHạn thanh toán: " + dueDate + ". Các khoản thu giữ theo bản nháp đã lưu.";
        }
        if (!DialogUtil.confirm(this, "Bạn muốn " + label + " hóa đơn " + code + "?" + note)) {
            return;
        }
        Long invId = selectedInvoiceId;
        AsyncTask.run(this, () -> controller.changeInvoiceStatus(invId, action, dueDate), msg -> {
            clearForm();
            DialogUtil.showInfo(this, msg);
            loadInvoices();
        }, ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void clearForm() {
        selectedInvoiceId = null;
        invoiceTable.clearSelection();
        detailModel.setRowCount(0);
        txtInvoiceCode.setText("");
        txtContractId.setText("");
        txtBillingMonth.setText(LocalDate.now().withDayOfMonth(1).toString());
        txtIssuedDate.setText("");
        txtDueDate.setText("");
        resetCharges();
        txtServiceAmount.setText("");
        txtNotes.setText("");
    }
}
