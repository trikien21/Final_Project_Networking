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
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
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
        "User ID", "Ten dang nhap", "Vai tro", "Tenant ID", "Trang thai", "Ngay tao"
    };

    private final UserController controller;

    private JTextField txtSearch;
    private JComboBox<String> cboFilterRole;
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
        loadUsers();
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
                BorderFactory.createEmptyBorder(12, 16, 12, 16)
        ));

        bar.add(UITheme.createLabel("Tim username:"));
        txtSearch = UITheme.createTextField(16);
        bar.add(txtSearch);

        bar.add(UITheme.createLabel("Vai tro:"));
        cboFilterRole = new JComboBox<>(new String[]{"TAT CA", "ADMIN", "TENANT"});
        cboFilterRole.setFont(UITheme.FONT_BODY);
        bar.add(cboFilterRole);

        JButton btnSearch = UITheme.createPrimaryButton("Tim kiem");
        btnSearch.addActionListener(e -> searchUsers());
        bar.add(btnSearch);

        JButton btnReload = UITheme.createSecondaryButton("Tai lai");
        btnReload.addActionListener(e -> {
            txtSearch.setText("");
            cboFilterRole.setSelectedIndex(0);
            loadUsers();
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
                selectedUserId = idObj != null ? Long.valueOf(String.valueOf(idObj)) : null;
                txtUsername.setText(str(tableModel.getValueAt(r, 1)));
                cboRole.setSelectedItem(str(tableModel.getValueAt(r, 2)));
                txtTenantId.setText(str(tableModel.getValueAt(r, 3)));
                cboStatus.setSelectedItem(str(tableModel.getValueAt(r, 4)));
                txtPassword.setText("");
                syncTenantFieldState();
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
                BorderFactory.createEmptyBorder(16, 16, 16, 16)
        ));

        JLabel lblTitle = new JLabel("Quan ly tai khoan");
        lblTitle.setFont(UITheme.FONT_SUBTITLE);
        lblTitle.setForeground(UITheme.TEXT_PRIMARY);
        card.add(lblTitle, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        txtUsername = UITheme.createTextField(15);
        txtPassword = UITheme.createPasswordField(15);
        cboRole = new JComboBox<>(new String[]{"TENANT", "ADMIN"});
        cboRole.setFont(UITheme.FONT_BODY);
        cboRole.addActionListener(e -> syncTenantFieldState());

        txtTenantId = UITheme.createTextField(15);
        cboStatus = new JComboBox<>(new String[]{"ACTIVE", "LOCKED", "INACTIVE"});
        cboStatus.setFont(UITheme.FONT_BODY);

        int r = 0;
        r = addField(form, gbc, r, "Ten dang nhap (*)", txtUsername);
        r = addField(form, gbc, r, "Mat khau (khi tao moi) (*)", txtPassword);
        r = addField(form, gbc, r, "Vai tro", cboRole);
        r = addField(form, gbc, r, "Tenant ID (chi danh cho TENANT)", txtTenantId);
        addField(form, gbc, r, "Trang thai", cboStatus);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(UITheme.BG_CARD);
        wrapper.add(form, BorderLayout.NORTH);
        card.add(wrapper, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(2, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnCreate = UITheme.createSuccessButton("Tao tai khoan");
        btnCreate.addActionListener(e -> handleCreate());

        JButton btnStatus = UITheme.createPrimaryButton("Doi trang thai");
        btnStatus.addActionListener(e -> handleUpdateStatus());

        JButton btnReset = UITheme.createButton("Dat lai MK", UITheme.WARNING);
        btnReset.addActionListener(e -> handleResetPassword());

        JButton btnClear = UITheme.createSecondaryButton("Lam moi");
        btnClear.addActionListener(e -> clearForm());

        actions.add(btnCreate);
        actions.add(btnStatus);
        actions.add(btnReset);
        actions.add(btnClear);
        card.add(actions, BorderLayout.SOUTH);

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

    private int addField(JPanel panel, GridBagConstraints gbc, int row, String label, Component comp) {
        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 3, 0);
        panel.add(UITheme.createLabel(label), gbc);

        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 10, 0);
        panel.add(comp, gbc);
        return row;
    }

    private void loadUsers() {
        AsyncTask.run(this, controller::getAllUsers, this::renderTable,
                err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void searchUsers() {
        String kw = txtSearch.getText();
        String role = String.valueOf(cboFilterRole.getSelectedItem());
        AsyncTask.run(this, () -> controller.searchUsers(kw, role), this::renderTable,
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
            DialogUtil.showWarning(this, "Vui long chon mot tai khoan trong bang.");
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
            DialogUtil.showWarning(this, "Vui long chon tai khoan can dat lai mat khau.");
            return;
        }
        String newPwd = JOptionPane.showInputDialog(this, "Nhap mat khau moi (toi thieu 6 ky tu):");
        if (newPwd == null) {
            return;
        }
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

    private String str(Object val) {
        return val == null ? "" : String.valueOf(val);
    }
}
