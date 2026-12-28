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

import client.controller.ContractController;
import client.network.SocketClient;
import client.ui.common.AsyncTask;
import client.ui.common.DialogUtil;
import client.ui.common.TableUtil;
import client.ui.common.UITheme;

public class ContractPanel extends JPanel {
    private static final String[] COLUMNS = {
            "ID", "Mã hợp đồng", "ID phòng", "Phòng", "ID người thuê", "Người thuê",
            "Bắt đầu", "Kết thúc", "Tiền thuê", "Tiền cọc", "Ngày thu", "Trạng thái", "Điều khoản"
    };
    private static final String[] STATUS_OPTIONS = {
            "DRAFT", "ACTIVE", "ENDED", "TERMINATED", "CANCELLED"
    };

    private final ContractController controller;

    private JTextField txtSearch;
    private JComboBox<String> cboFilterStatus;
    private DefaultTableModel tableModel;
    private JTable table;

    private Long selectedContractId = null;
    private JTextField txtContractCode;
    private JTextField txtRoomId;
    private JTextField txtTenantId;
    private JTextField txtStartDate;
    private JTextField txtEndDate;
    private JTextField txtMonthlyRent;
    private JTextField txtDeposit;
    private JTextField txtDueDay;
    private JComboBox<String> cboStatus;
    private JTextArea txtTerms;

    public ContractPanel(SocketClient socketClient) {
        this.controller = new ContractController(socketClient);
        initUI();
        AsyncTask.onShow(this, this::loadContracts);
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

        left.add(UITheme.createLabel("Tìm mã, phòng, tên"));
        txtSearch = UITheme.createTextField(18);
        left.add(txtSearch);

        left.add(UITheme.createLabel("Trạng thái"));
        cboFilterStatus = UITheme.comboBox(new String[] {
                "TAT CA", "DRAFT", "ACTIVE", "ENDED", "TERMINATED", "CANCELLED"
        });
        left.add(cboFilterStatus);

        JButton btnSearch = UITheme.createPrimaryButton("Tìm");
        btnSearch.addActionListener(e -> searchContracts());
        left.add(btnSearch);

        JButton btnRefresh = UITheme.createSecondaryButton("Tải lại");
        btnRefresh.addActionListener(e -> {
            txtSearch.setText("");
            cboFilterStatus.setSelectedIndex(0);
            loadContracts();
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
        card.setPreferredSize(new Dimension(340, 0));
        card.setBackground(UITheme.BG_CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)));

        JLabel lblFormTitle = new JLabel("Chi tiết hợp đồng");
        lblFormTitle.setFont(UITheme.FONT_SUBTITLE);
        lblFormTitle.setForeground(UITheme.TEXT_PRIMARY);
        card.add(lblFormTitle, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        txtContractCode = UITheme.createTextField(15);
        txtRoomId = UITheme.createTextField(15);
        txtTenantId = UITheme.createTextField(15);
        txtStartDate = UITheme.createTextField(15);
        txtEndDate = UITheme.createTextField(15);
        txtMonthlyRent = UITheme.createTextField(15);
        txtDeposit = UITheme.createTextField(15);
        txtDeposit.setText("0");
        txtDueDay = UITheme.createTextField(15);
        txtDueDay.setText("5");
        cboStatus = UITheme.comboBox(STATUS_OPTIONS);

        txtTerms = new JTextArea(2, 15);
        txtTerms.setFont(UITheme.FONT_BODY);
        txtTerms.setLineWrap(true);
        txtTerms.setWrapStyleWord(true);
        JScrollPane termsScroll = new JScrollPane(txtTerms);
        termsScroll.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));

        int row = 0;
        row = addField(form, gbc, row, "Mã hợp đồng (*)", txtContractCode);
        row = addField(form, gbc, row, "ID phòng (*)", txtRoomId);
        row = addField(form, gbc, row, "ID người thuê (*)", txtTenantId);
        row = addField(form, gbc, row, "Ngày bắt đầu (yyyy-MM-dd) (*)", txtStartDate);
        row = addField(form, gbc, row, "Ngày kết thúc (yyyy-MM-dd) (*)", txtEndDate);
        row = addField(form, gbc, row, "Tiền thuê hằng tháng (*)", txtMonthlyRent);
        row = addField(form, gbc, row, "Tiền đặt cọc (*)", txtDeposit);
        row = addField(form, gbc, row, "Ngày thu tiền (1–28) (*)", txtDueDay);
        row = addField(form, gbc, row, "Trạng thái", cboStatus);
        addField(form, gbc, row, "Điều khoản, ghi chú", termsScroll);

        JPanel formWrapper = new JPanel(new BorderLayout());
        formWrapper.setBackground(UITheme.BG_CARD);
        formWrapper.add(form, BorderLayout.NORTH);
        card.add(new JScrollPane(formWrapper), BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(3, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnCreate = UITheme.createSuccessButton("Tạo mới");
        btnCreate.addActionListener(e -> handleCreate());

        JButton btnUpdate = UITheme.createPrimaryButton("Cập nhật");
        btnUpdate.addActionListener(e -> handleUpdate());

        JButton btnActivate = UITheme.createButton("Kích hoạt", UITheme.SUCCESS);
        btnActivate.addActionListener(e -> handleChangeStatus("ACTIVATE_CONTRACT", "ACTIVE", "kích hoạt"));

        JButton btnEnd = UITheme.createButton("Kết thúc", UITheme.WARNING);
        btnEnd.addActionListener(e -> handleChangeStatus("END_CONTRACT", "ENDED", "kết thúc"));

        JButton btnTerminate = UITheme.createDangerButton("Chấm dứt");
        btnTerminate.addActionListener(e -> handleChangeStatus("TERMINATE_CONTRACT", "TERMINATED", "chấm dứt sớm"));

        JButton btnClear = UITheme.createSecondaryButton("Làm mới");
        btnClear.addActionListener(e -> clearForm());

        actions.add(btnCreate);
        actions.add(btnUpdate);
        actions.add(btnActivate);
        actions.add(btnEnd);
        actions.add(btnTerminate);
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

    private void loadContracts() {
        AsyncTask.run(
                this,
                controller::getAllContracts,
                this::renderTable,
                err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void searchContracts() {
        String kw = txtSearch.getText();
        String st = String.valueOf(cboFilterStatus.getSelectedItem());
        AsyncTask.run(
                this,
                () -> controller.searchContracts(kw, st),
                this::renderTable,
                err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void renderTable(List<Map<String, Object>> list) {
        tableModel.setRowCount(0);
        for (Map<String, Object> c : list) {
            tableModel.addRow(new Object[] {
                    c.get("contractId"),
                    c.get("contractCode"),
                    c.get("roomId"),
                    c.get("roomCode"),
                    c.get("tenantId"),
                    c.get("tenantName"),
                    c.get("startDate"),
                    c.get("endDate"),
                    c.get("monthlyRent"),
                    c.get("depositAmount"),
                    c.get("paymentDueDay"),
                    c.get("status"),
                    c.get("terms")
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
        selectedContractId = idObj != null ? Long.valueOf(String.valueOf(idObj)) : null;

        txtContractCode.setText(str(tableModel.getValueAt(r, 1)));
        txtRoomId.setText(str(tableModel.getValueAt(r, 2)));
        txtTenantId.setText(str(tableModel.getValueAt(r, 4)));
        txtStartDate.setText(str(tableModel.getValueAt(r, 6)));
        txtEndDate.setText(str(tableModel.getValueAt(r, 7)));
        txtMonthlyRent.setText(str(tableModel.getValueAt(r, 8)));
        txtDeposit.setText(str(tableModel.getValueAt(r, 9)));
        txtDueDay.setText(str(tableModel.getValueAt(r, 10)));
        cboStatus.setSelectedItem(str(tableModel.getValueAt(r, 11)));
        txtTerms.setText(str(tableModel.getValueAt(r, 12)));
    }

    private Map<String, Object> collectFormData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("contractCode", txtContractCode.getText().trim());
        data.put("roomId", Long.parseLong(txtRoomId.getText().trim()));
        data.put("tenantId", Long.parseLong(txtTenantId.getText().trim()));
        data.put("startDate", txtStartDate.getText().trim());
        data.put("endDate", txtEndDate.getText().trim());
        data.put("monthlyRent", new BigDecimal(txtMonthlyRent.getText().trim()));
        data.put("depositAmount", new BigDecimal(txtDeposit.getText().trim()));
        data.put("paymentDueDay", Integer.parseInt(txtDueDay.getText().trim()));
        data.put("status", String.valueOf(cboStatus.getSelectedItem()));
        data.put("terms", txtTerms.getText().trim());
        return data;
    }

    private void handleCreate() {
        String err = controller.validate(
                txtContractCode.getText(), txtRoomId.getText(), txtTenantId.getText(),
                txtStartDate.getText(), txtEndDate.getText(),
                txtMonthlyRent.getText(), txtDeposit.getText(), txtDueDay.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Map<String, Object> data = collectFormData();
        AsyncTask.run(
                this,
                () -> controller.createContract(data),
                msg -> {
                    DialogUtil.showInfo(this, msg);
                    clearForm();
                    loadContracts();
                },
                ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void handleUpdate() {
        if (selectedContractId == null) {
            DialogUtil.showWarning(this, "Chọn hợp đồng cần cập nhật.");
            return;
        }
        String err = controller.validate(
                txtContractCode.getText(), txtRoomId.getText(), txtTenantId.getText(),
                txtStartDate.getText(), txtEndDate.getText(),
                txtMonthlyRent.getText(), txtDeposit.getText(), txtDueDay.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Long id = selectedContractId;
        Map<String, Object> data = collectFormData();
        AsyncTask.run(
                this,
                () -> controller.updateContract(id, data),
                msg -> {
                    DialogUtil.showInfo(this, msg);
                    clearForm();
                    loadContracts();
                },
                ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void handleChangeStatus(String action, String targetStatus, String label) {
        if (selectedContractId == null) {
            DialogUtil.showWarning(this, "Chọn một hợp đồng trong bảng.");
            return;
        }
        if (!DialogUtil.confirm(this, "Bạn muốn " + label + " hợp đồng " + txtContractCode.getText() + "?")) {
            return;
        }
        Long id = selectedContractId;
        AsyncTask.run(
                this,
                () -> controller.changeStatus(id, action, targetStatus),
                msg -> {
                    DialogUtil.showInfo(this, msg);
                    clearForm();
                    loadContracts();
                },
                ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void clearForm() {
        selectedContractId = null;
        table.clearSelection();
        txtContractCode.setText("");
        txtRoomId.setText("");
        txtTenantId.setText("");
        txtStartDate.setText("");
        txtEndDate.setText("");
        txtMonthlyRent.setText("");
        txtDeposit.setText("0");
        txtDueDay.setText("5");
        cboStatus.setSelectedIndex(0);
        txtTerms.setText("");
    }

    private String str(Object val) {
        return val == null ? "" : String.valueOf(val);
    }
}
