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
        txtSearch = UITheme.createTextField(15);
        cboFilterStatus = UITheme.comboBox(new String[] {
                "TAT CA", "DRAFT", "ACTIVE", "ENDED", "TERMINATED", "CANCELLED"
        });
        return TableUtil.searchBar("Tìm mã, phòng, tên", txtSearch, cboFilterStatus,
                this::searchContracts, this::loadContracts);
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
        FormPanel card = new FormPanel("Chi tiết hợp đồng");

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

        card.addField("Mã hợp đồng (*)", txtContractCode);
        card.addField("ID phòng (*)", txtRoomId);
        card.addField("ID người thuê (*)", txtTenantId);
        card.addField("Ngày bắt đầu (yyyy-MM-dd) (*)", txtStartDate);
        card.addField("Ngày kết thúc (yyyy-MM-dd) (*)", txtEndDate);
        card.addField("Tiền thuê hằng tháng (*)", txtMonthlyRent);
        card.addField("Tiền đặt cọc (*)", txtDeposit);
        card.addField("Ngày thu tiền (1–28) (*)", txtDueDay);
        card.addField("Trạng thái", cboStatus);
        txtTerms = card.addTextArea("Điều khoản, ghi chú", 2);

        JButton btnCreate = UITheme.createSuccessButton("Tạo mới");
        btnCreate.addActionListener(e -> handleCreate());

        JButton btnUpdate = UITheme.createPrimaryButton("Cập nhật");
        btnUpdate.addActionListener(e -> handleUpdate());

        JButton btnActivate = UITheme.createButton("Kích hoạt", UITheme.SUCCESS);
        btnActivate.addActionListener(e -> handleChangeStatus("ACTIVATE_CONTRACT", "kích hoạt"));

        JButton btnEnd = UITheme.createButton("Kết thúc", UITheme.WARNING);
        btnEnd.addActionListener(e -> handleChangeStatus("END_CONTRACT", "kết thúc"));

        JButton btnTerminate = UITheme.createDangerButton("Chấm dứt");
        btnTerminate.addActionListener(e -> handleChangeStatus("TERMINATE_CONTRACT", "chấm dứt sớm"));

        JButton btnClear = UITheme.createSecondaryButton("Làm mới");
        btnClear.addActionListener(e -> clearForm());

        card.setActions(btnCreate, btnUpdate, btnActivate, btnEnd, btnTerminate, btnClear);
        return card;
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

    private void handleChangeStatus(String action, String label) {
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
                () -> controller.changeStatus(id, action),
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
}
