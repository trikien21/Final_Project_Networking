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
        "ID", "Ma HD", "Contract ID", "Ky HD", "Ngay PH", "Han TT",
        "Tong tien", "Da tra", "Con lai", "Trang thai", "Ghi chu"
    };
    private static final String[] DETAIL_COLS = {
        "Loai khoan thu", "Dien giai", "So luong", "Don vi", "Don gia", "Thanh tien"
    };

    private final InvoiceController controller;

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
        loadInvoices();
    }

    private void initUI() {
        setLayout(new BorderLayout(16, 16));
        setBackground(UITheme.BG_LIGHT);

        add(createToolbar(), BorderLayout.NORTH);
        add(createTablesArea(), BorderLayout.CENTER);
        add(createFormCard(), BorderLayout.EAST);
    }

    private JPanel createToolbar() {
        JPanel bar = new JPanel(new BorderLayout(10, 0));
        bar.setBackground(UITheme.BG_CARD);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)
        ));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setBackground(UITheme.BG_CARD);

        left.add(UITheme.createLabel("Tim kiem (Ma HD/Contract/Ky):"));
        txtSearch = UITheme.createTextField(16);
        left.add(txtSearch);

        left.add(UITheme.createLabel("Trang thai:"));
        cboFilterStatus = new JComboBox<>(new String[]{
            "TAT CA", "DRAFT", "ISSUED", "PARTIALLY_PAID", "PAID", "CANCELLED"
        });
        cboFilterStatus.setFont(UITheme.FONT_BODY);
        left.add(cboFilterStatus);

        JButton btnSearch = UITheme.createPrimaryButton("Tim kiem");
        btnSearch.addActionListener(e -> searchInvoices());
        left.add(btnSearch);

        JButton btnRefresh = UITheme.createSecondaryButton("Tai lai");
        btnRefresh.addActionListener(e -> {
            txtSearch.setText("");
            cboFilterStatus.setSelectedIndex(0);
            loadInvoices();
        });
        left.add(btnRefresh);

        bar.add(left, BorderLayout.WEST);
        return bar;
    }

    private JSplitPane createTablesArea() {
        // Bang hoa don o tren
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

        // Bang chi tiet khoan thu o duoi
        JPanel bottomCard = new JPanel(new BorderLayout(0, 6));
        bottomCard.setBackground(UITheme.BG_CARD);
        bottomCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JLabel lblDetail = new JLabel("Chi tiet cac khoan thu cua hoa don dang chon");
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
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setPreferredSize(new Dimension(340, 0));
        card.setBackground(UITheme.BG_CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)
        ));

        JLabel lblTitle = new JLabel("Lap hoa don & Thao tac");
        lblTitle.setFont(UITheme.FONT_SUBTITLE);
        lblTitle.setForeground(UITheme.TEXT_PRIMARY);
        card.add(lblTitle, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        txtInvoiceCode = UITheme.createTextField(15);
        txtContractId = UITheme.createTextField(15);
        txtBillingMonth = UITheme.createTextField(15);
        txtBillingMonth.setText("2026-12-01");
        txtIssuedDate = UITheme.createTextField(15);
        txtIssuedDate.setText("2026-12-28");
        txtDueDate = UITheme.createTextField(15);
        txtDueDate.setText("2027-01-05");
        txtRentAmount = UITheme.createTextField(15);
        txtElectricityAmount = UITheme.createTextField(15);
        txtWaterAmount = UITheme.createTextField(15);
        txtServiceAmount = UITheme.createTextField(15);
        txtNotes = UITheme.createTextField(15);

        int r = 0;
        r = addField(form, gbc, r, "Ma hoa don (*)", txtInvoiceCode);
        r = addField(form, gbc, r, "ID Hop dong (*)", txtContractId);
        r = addField(form, gbc, r, "Ky hoa don (yyyy-MM-01) (*)", txtBillingMonth);
        r = addField(form, gbc, r, "Ngay phat hanh (yyyy-MM-dd)", txtIssuedDate);
        r = addField(form, gbc, r, "Ngay den han (yyyy-MM-dd) (*)", txtDueDate);
        r = addField(form, gbc, r, "Tien phong (RENT)", txtRentAmount);
        r = addField(form, gbc, r, "Tien dien (ELECTRICITY)", txtElectricityAmount);
        r = addField(form, gbc, r, "Tien nuoc (WATER)", txtWaterAmount);
        r = addField(form, gbc, r, "Phi dich vu khac (SERVICE)", txtServiceAmount);
        addField(form, gbc, r, "Ghi chu", txtNotes);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(UITheme.BG_CARD);
        wrapper.add(form, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(wrapper);
        scroll.setBorder(null);
        card.add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(2, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnCreate = UITheme.createSuccessButton("Lap hoa don");
        btnCreate.addActionListener(e -> handleCreate());

        JButton btnIssue = UITheme.createPrimaryButton("Phat hanh");
        btnIssue.addActionListener(e -> handleChangeStatus("ISSUE_INVOICE", "ISSUED", "phat hanh"));

        JButton btnCancel = UITheme.createDangerButton("Huy hoa don");
        btnCancel.addActionListener(e -> handleChangeStatus("CANCEL_INVOICE", "CANCELLED", "huy"));

        JButton btnClear = UITheme.createSecondaryButton("Lam moi");
        btnClear.addActionListener(e -> clearForm());

        actions.add(btnCreate);
        actions.add(btnIssue);
        actions.add(btnCancel);
        actions.add(btnClear);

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
                inv.get("issuedDate"),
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

    private void handleCreate() {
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
        addDetailIfPositive(details, "RENT", "Tien phong ky " + txtBillingMonth.getText().trim(), "thang", txtRentAmount.getText());
        addDetailIfPositive(details, "ELECTRICITY", "Tien dien ky " + txtBillingMonth.getText().trim(), "ky", txtElectricityAmount.getText());
        addDetailIfPositive(details, "WATER", "Tien nuoc ky " + txtBillingMonth.getText().trim(), "ky", txtWaterAmount.getText());
        addDetailIfPositive(details, "SERVICE", "Phi dich vu khac", "thang", txtServiceAmount.getText());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("invoiceCode", txtInvoiceCode.getText().trim());
        data.put("contractId", Long.parseLong(txtContractId.getText().trim()));
        data.put("billingMonth", txtBillingMonth.getText().trim());
        data.put("issuedDate", txtIssuedDate.getText().trim().isEmpty() ? null : txtIssuedDate.getText().trim());
        data.put("dueDate", txtDueDate.getText().trim());
        data.put("status", "ISSUED");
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

    private void handleChangeStatus(String action, String targetStatus, String label) {
        if (selectedInvoiceId == null) {
            DialogUtil.showWarning(this, "Vui long chon mot hoa don trong bang.");
            return;
        }
        if (!DialogUtil.confirm(this, "Ban co chac muon " + label + " hoa don " + txtInvoiceCode.getText() + "?")) {
            return;
        }
        Long invId = selectedInvoiceId;
        AsyncTask.run(this, () -> controller.changeInvoiceStatus(invId, action, targetStatus), msg -> {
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
        txtRentAmount.setText("");
        txtElectricityAmount.setText("");
        txtWaterAmount.setText("");
        txtServiceAmount.setText("");
        txtNotes.setText("");
    }

    private String str(Object val) {
        return val == null ? "" : String.valueOf(val);
    }
}
