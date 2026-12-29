package client.ui.admin;

import client.ui.common.FormPanel;
import static client.ui.common.TableUtil.str;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

import client.controller.UserController;
import client.network.SocketClient;
import client.ui.common.AsyncTask;
import client.ui.common.DialogUtil;
import client.ui.common.TableUtil;
import client.ui.common.UITheme;

public class UserPanel extends JPanel {
    private static final String[] COLUMNS = {
        "ID tài khoản", "Tên đăng nhập", "Vai trò", "ID người thuê", "Trạng thái", "Ngày tạo"
    };

    private final UserController controller;

    private DefaultTableModel tableModel;
    private JTable table;

    private Long selectedUserId = null;
    private JTextField txtUsername;
    private JPasswordField txtPassword;
    private JComboBox<String> cboRole;
    private JTextField txtTenantId;
    private JComboBox<String> cboStatus;

    public UserPanel(SocketClient socketClient) {
        this.controller = new UserController(socketClient);
        initUI();
        AsyncTask.onShow(this, this::loadUsers);
    }

    private void initUI() {
        setLayout(new BorderLayout(16, 16));
        setBackground(UITheme.BG_LIGHT);

        JButton reload = UITheme.createSecondaryButton("Tải lại");
        reload.addActionListener(e -> loadUsers());
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        toolbar.setOpaque(false);
        toolbar.add(reload);
        add(toolbar, BorderLayout.NORTH);
        add(createTableCard(), BorderLayout.CENTER);
        add(createFormCard(), BorderLayout.EAST);
    }

    private JPanel createTableCard() {
        tableModel = TableUtil.createReadOnlyModel(COLUMNS);
        table = new JTable(tableModel);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0) {
                int r = table.convertRowIndexToModel(table.getSelectedRow());
                Object idObj = tableModel.getValueAt(r, 0);
                selectedUserId = idObj != null ? Long.valueOf(String.valueOf(idObj)) : null;
                txtUsername.setText(str(tableModel.getValueAt(r, 1)));
                cboRole.setSelectedItem(str(tableModel.getValueAt(r, 2)));
                txtTenantId.setText(str(tableModel.getValueAt(r, 3)));
                cboStatus.setSelectedItem(str(tableModel.getValueAt(r, 4)));
                txtPassword.setText("");
                syncTenantFieldState();
            }
        });

        return TableUtil.tableCard(table);
    }

    private JPanel createFormCard() {
        FormPanel card = new FormPanel("Quản lý tài khoản");

        txtUsername = UITheme.createTextField(15);
        txtPassword = UITheme.createPasswordField(15);
        cboRole = UITheme.comboBox(new String[]{"TENANT", "ADMIN"});
        cboRole.addActionListener(e -> syncTenantFieldState());

        txtTenantId = UITheme.createTextField(15);
        cboStatus = UITheme.comboBox(new String[]{"ACTIVE", "LOCKED", "INACTIVE"});

        card.addField("Tên đăng nhập (*)", txtUsername);
        card.addField("Mật khẩu khi tạo mới (*)", txtPassword);
        card.addField("Vai trò", cboRole);
        card.addField("ID người thuê (nếu có)", txtTenantId);
        card.addField("Trạng thái", cboStatus);

        JButton btnCreate = UITheme.createSuccessButton("Tạo tài khoản");
        btnCreate.addActionListener(e -> handleCreate());

        JButton btnStatus = UITheme.createPrimaryButton("Đổi trạng thái");
        btnStatus.addActionListener(e -> handleUpdateStatus());

        JButton btnReset = UITheme.createButton("Đặt lại mật khẩu", UITheme.WARNING);
        btnReset.addActionListener(e -> handleResetPassword());

        JButton btnClear = UITheme.createSecondaryButton("Làm mới");
        btnClear.addActionListener(e -> clearForm());

        card.setActions(btnCreate, btnStatus, btnReset, btnClear);

        syncTenantFieldState();
        return card;
    }

    private void syncTenantFieldState() {
        boolean isAdmin = "ADMIN".equals(cboRole.getSelectedItem());
        txtTenantId.setEnabled(!isAdmin);
        if (isAdmin) {
            txtTenantId.setText("");
        }
    }

    private void loadUsers() {
        AsyncTask.run(this, controller::getAllUsers, this::renderTable,
                err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void renderTable(List<Map<String, Object>> list) {
        tableModel.setRowCount(0);
        for (Map<String, Object> u : list) {
            tableModel.addRow(new Object[]{
                u.get("userId"), u.get("username"), u.get("role"),
                u.get("tenantId"), u.get("status"), u.get("createdAt")
            });
        }
    }

    private void handleCreate() {
        String username = txtUsername.getText();
        String password = new String(txtPassword.getPassword());
        String role = String.valueOf(cboRole.getSelectedItem());
        String tenantIdStr = txtTenantId.getText();

        String err = controller.validateCreate(username, password, role, tenantIdStr);
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("username", username.trim());
        data.put("password", password);
        data.put("role", role);
        data.put("tenantId", "TENANT".equals(role) ? Long.parseLong(tenantIdStr.trim()) : null);
        data.put("status", String.valueOf(cboStatus.getSelectedItem()));

        AsyncTask.run(this, () -> controller.createUser(data), msg -> {
            DialogUtil.showInfo(this, msg);
            clearForm();
            loadUsers();
        }, ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void handleUpdateStatus() {
        if (selectedUserId == null) {
            DialogUtil.showWarning(this, "Chọn một tài khoản trong bảng.");
            return;
        }
        Long id = selectedUserId;
        String newStatus = String.valueOf(cboStatus.getSelectedItem());
        AsyncTask.run(this, () -> controller.updateStatus(id, newStatus), msg -> {
            DialogUtil.showInfo(this, msg);
            loadUsers();
        }, ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void handleResetPassword() {
        if (selectedUserId == null) {
            DialogUtil.showWarning(this, "Chọn tài khoản cần đặt lại mật khẩu.");
            return;
        }
        JPasswordField password = UITheme.createPasswordField(18);
        Object[] fields = {"Nhập mật khẩu mới (ít nhất 6 ký tự)", password};
        int choice = JOptionPane.showConfirmDialog(this, fields, "Đặt lại mật khẩu",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;
        String newPwd = new String(password.getPassword());
        Long id = selectedUserId;
        AsyncTask.run(this, () -> controller.resetPassword(id, newPwd),
                msg -> DialogUtil.showInfo(this, msg),
                ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void clearForm() {
        selectedUserId = null;
        table.clearSelection();
        txtUsername.setText("");
        txtPassword.setText("");
        cboRole.setSelectedIndex(0);
        txtTenantId.setText("");
        cboStatus.setSelectedIndex(0);
        syncTenantFieldState();
    }
}
