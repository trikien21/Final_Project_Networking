package client.ui.admin;

import java.awt.BorderLayout;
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
import javax.swing.JPanel;
import javax.swing.JScrollPane;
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
            "ID", "Ho va ten", "CCCD", "So dien thoai", "Email", "Ngay sinh", "Dia chi", "Trang thai"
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
        loadTenants();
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

        left.add(UITheme.createLabel("Tim kiem (Ten/SDT/CCCD):"));
        txtSearch = UITheme.createTextField(18);
        left.add(txtSearch);

        left.add(UITheme.createLabel("Trang thai:"));
        cboFilterStatus = new JComboBox<>(new String[] { "TAT CA", "ACTIVE", "INACTIVE" });
        cboFilterStatus.setFont(UITheme.FONT_BODY);
        left.add(cboFilterStatus);

        JButton btnSearch = UITheme.createPrimaryButton("Tim kiem");
        btnSearch.addActionListener(e -> searchTenants());
        left.add(btnSearch);

        JButton btnRefresh = UITheme.createSecondaryButton("Tai lai");
        btnRefresh.addActionListener(e -> {
            txtSearch.setText("");
            cboFilterStatus.setSelectedIndex(0);
            loadTenants();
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

        JLabel lblFormTitle = new JLabel("Ho so nguoi thue");
        lblFormTitle.setFont(UITheme.FONT_SUBTITLE);
        lblFormTitle.setForeground(UITheme.TEXT_PRIMARY);
        card.add(lblFormTitle, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        txtFullName = UITheme.createTextField(15);
        txtNationalId = UITheme.createTextField(15);
        txtPhone = UITheme.createTextField(15);
        txtEmail = UITheme.createTextField(15);
        txtDob = UITheme.createTextField(15);
        cboStatus = new JComboBox<>(STATUS_OPTIONS);
        cboStatus.setFont(UITheme.FONT_BODY);

        txtAddress = new JTextArea(2, 15);
        txtAddress.setFont(UITheme.FONT_BODY);
        txtAddress.setLineWrap(true);
        txtAddress.setWrapStyleWord(true);
        JScrollPane addrScroll = new JScrollPane(txtAddress);
        addrScroll.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));

        int row = 0;
        row = addField(form, gbc, row, "Ho va ten (*)", txtFullName);
        row = addField(form, gbc, row, "So CCCD", txtNationalId);
        row = addField(form, gbc, row, "So dien thoai (*)", txtPhone);
        row = addField(form, gbc, row, "Email", txtEmail);
        row = addField(form, gbc, row, "Ngay sinh (yyyy-MM-dd)", txtDob);
        row = addField(form, gbc, row, "Trang thai", cboStatus);
        addField(form, gbc, row, "Dia chi thuong tru", addrScroll);

        JPanel formWrapper = new JPanel(new BorderLayout());
        formWrapper.setBackground(UITheme.BG_CARD);
        formWrapper.add(form, BorderLayout.NORTH);
        card.add(new JScrollPane(formWrapper), BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(2, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnAdd = UITheme.createSuccessButton("Them moi");
        btnAdd.addActionListener(e -> handleAdd());

        JButton btnUpdate = UITheme.createPrimaryButton("Cap nhat");
        btnUpdate.addActionListener(e -> handleUpdate());

        JButton btnDelete = UITheme.createDangerButton("Xoa");
        btnDelete.addActionListener(e -> handleDelete());

        JButton btnClear = UITheme.createSecondaryButton("Lam moi");
        btnClear.addActionListener(e -> clearForm());

        actions.add(btnAdd);
        actions.add(btnUpdate);
        actions.add(btnDelete);
        actions.add(btnClear);

        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private int addField(JPanel panel, GridBagConstraints gbc, int row, String label, java.awt.Component comp) {
        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 4, 0);
        panel.add(UITheme.createLabel(label), gbc);

        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 10, 0);
        panel.add(comp, gbc);
        return row;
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
            DialogUtil.showWarning(this, "Vui long chon mot nguoi thue de cap nhat.");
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
            DialogUtil.showWarning(this, "Vui long chon mot nguoi thue de xoa.");
            return;
        }
        if (!DialogUtil.confirm(this, "Ban co chac muon xoa nguoi thue " + txtFullName.getText() + " khong?")) {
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

    private String str(Object val) {
        return val == null ? "" : String.valueOf(val);
    }
}