package client.ui.admin;

import client.ui.common.FormPanel;
import static client.ui.common.TableUtil.str;

import java.awt.BorderLayout;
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

import client.controller.TenantController;
import client.network.SocketClient;
import client.ui.common.AsyncTask;
import client.ui.common.DialogUtil;
import client.ui.common.TableUtil;
import client.ui.common.UITheme;

public class TenantPanel extends JPanel {
    private static final String[] COLUMNS = {
            "ID", "Họ và tên", "CCCD", "Điện thoại", "Email", "Ngày sinh", "Địa chỉ", "Trạng thái"
    };
    private static final String[] STATUS_OPTIONS = { "ACTIVE", "INACTIVE" };

    private final TenantController controller;

    private JTextField txtSearch;
    private JComboBox<String> cboFilterStatus;
    private DefaultTableModel tableModel;
    private JTable table;

    private Long selectedTenantId = null;
    private JTextField txtFullName;
    private JTextField txtNationalId;
    private JTextField txtPhone;
    private JTextField txtEmail;
    private JTextField txtDob;
    private JTextArea txtAddress;
    private JComboBox<String> cboStatus;

    public TenantPanel(SocketClient socketClient) {
        this.controller = new TenantController(socketClient);
        initUI();
        AsyncTask.onShow(this, this::loadTenants);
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
        cboFilterStatus = UITheme.comboBox(new String[] { "TAT CA", "ACTIVE", "INACTIVE" });
        return TableUtil.searchBar("Tên, SĐT, CCCD", txtSearch, cboFilterStatus,
                this::searchTenants, this::loadTenants);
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
        FormPanel card = new FormPanel("Hồ sơ người thuê");

        txtFullName = UITheme.createTextField(15);
        txtNationalId = UITheme.createTextField(15);
        txtPhone = UITheme.createTextField(15);
        txtEmail = UITheme.createTextField(15);
        txtDob = UITheme.createTextField(15);
        cboStatus = UITheme.comboBox(STATUS_OPTIONS);

        card.addField("Họ và tên (*)", txtFullName);
        card.addField("Số CCCD", txtNationalId);
        card.addField("Số điện thoại (*)", txtPhone);
        card.addField("Email", txtEmail);
        card.addField("Ngày sinh (yyyy-MM-dd)", txtDob);
        card.addField("Trạng thái", cboStatus);
        txtAddress = card.addTextArea("Địa chỉ thường trú", 2);

        JButton btnAdd = UITheme.createSuccessButton("Thêm mới");
        btnAdd.addActionListener(e -> handleAdd());

        JButton btnUpdate = UITheme.createPrimaryButton("Cập nhật");
        btnUpdate.addActionListener(e -> handleUpdate());

        JButton btnDelete = UITheme.createDangerButton("Xóa");
        btnDelete.addActionListener(e -> handleDelete());

        JButton btnClear = UITheme.createSecondaryButton("Làm mới");
        btnClear.addActionListener(e -> clearForm());

        card.setActions(btnAdd, btnUpdate, btnDelete, btnClear);
        return card;
    }

    private void loadTenants() {
        AsyncTask.run(
                this,
                controller::getAllTenants,
                this::renderTable,
                err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void searchTenants() {
        String keyword = txtSearch.getText();
        String status = String.valueOf(cboFilterStatus.getSelectedItem());
        AsyncTask.run(
                this,
                () -> controller.searchTenants(keyword, status),
                this::renderTable,
                err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void renderTable(List<Map<String, Object>> tenants) {
        tableModel.setRowCount(0);
        for (Map<String, Object> t : tenants) {
            tableModel.addRow(new Object[] {
                    t.get("tenantId"),
                    t.get("fullName"),
                    t.get("nationalId"),
                    t.get("phone"),
                    t.get("email"),
                    t.get("dateOfBirth"),
                    t.get("address"),
                    t.get("status")
            });
        }
    }

    private void fillFormFromSelectedRow() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        Object idObj = tableModel.getValueAt(modelRow, 0);
        selectedTenantId = idObj != null ? Long.valueOf(String.valueOf(idObj)) : null;

        txtFullName.setText(str(tableModel.getValueAt(modelRow, 1)));
        txtNationalId.setText(str(tableModel.getValueAt(modelRow, 2)));
        txtPhone.setText(str(tableModel.getValueAt(modelRow, 3)));
        txtEmail.setText(str(tableModel.getValueAt(modelRow, 4)));
        txtDob.setText(str(tableModel.getValueAt(modelRow, 5)));
        txtAddress.setText(str(tableModel.getValueAt(modelRow, 6)));
        cboStatus.setSelectedItem(str(tableModel.getValueAt(modelRow, 7)));
    }

    private Map<String, Object> collectFormData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("fullName", txtFullName.getText().trim());
        data.put("nationalId", txtNationalId.getText().trim().isEmpty() ? null : txtNationalId.getText().trim());
        data.put("phone", txtPhone.getText().trim());
        data.put("email", txtEmail.getText().trim().isEmpty() ? null : txtEmail.getText().trim());
        data.put("dateOfBirth", txtDob.getText().trim().isEmpty() ? null : txtDob.getText().trim());
        data.put("address", txtAddress.getText().trim());
        data.put("status", String.valueOf(cboStatus.getSelectedItem()));
        return data;
    }

    private void handleAdd() {
        String err = controller.validate(
                txtFullName.getText(), txtPhone.getText(), txtEmail.getText(), txtDob.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Map<String, Object> data = collectFormData();
        AsyncTask.run(
                this,
                () -> controller.addTenant(data),
                msg -> {
                    DialogUtil.showInfo(this, msg);
                    clearForm();
                    loadTenants();
                },
                ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void handleUpdate() {
        if (selectedTenantId == null) {
            DialogUtil.showWarning(this, "Chọn người thuê cần cập nhật.");
            return;
        }
        String err = controller.validate(
                txtFullName.getText(), txtPhone.getText(), txtEmail.getText(), txtDob.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Long id = selectedTenantId;
        Map<String, Object> data = collectFormData();
        AsyncTask.run(
                this,
                () -> controller.updateTenant(id, data),
                msg -> {
                    DialogUtil.showInfo(this, msg);
                    clearForm();
                    loadTenants();
                },
                ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void handleDelete() {
        if (selectedTenantId == null) {
            DialogUtil.showWarning(this, "Chọn người thuê cần xóa.");
            return;
        }
        if (!DialogUtil.confirm(this, "Bạn muốn xóa người thuê " + txtFullName.getText() + " không?")) {
            return;
        }
        Long id = selectedTenantId;
        AsyncTask.run(
                this,
                () -> controller.deleteTenant(id),
                msg -> {
                    DialogUtil.showInfo(this, msg);
                    clearForm();
                    loadTenants();
                },
                ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void clearForm() {
        selectedTenantId = null;
        table.clearSelection();
        txtFullName.setText("");
        txtNationalId.setText("");
        txtPhone.setText("");
        txtEmail.setText("");
        txtDob.setText("");
        txtAddress.setText("");
        cboStatus.setSelectedIndex(0);
    }
}
