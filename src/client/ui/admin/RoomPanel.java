package client.ui.admin;

import java.awt.BorderLayout;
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

import client.controller.RoomController;
import client.network.SocketClient;
import client.ui.common.AsyncTask;
import client.ui.common.DialogUtil;
import client.ui.common.TableUtil;
import client.ui.common.UITheme;

public class RoomPanel extends JPanel {
    private static final String[] COLUMNS = {
            "ID", "Ma phong", "Tang", "Dien tich (m2)", "Gia thue", "Toi da", "Trang thai", "Mo ta"
    };
    private static final String[] STATUS_OPTIONS = {
            "AVAILABLE", "OCCUPIED", "MAINTENANCE", "INACTIVE"
    };

    private final RoomController controller;

    private JTextField txtSearch;
    private JComboBox<String> cboFilterStatus;
    private DefaultTableModel tableModel;
    private JTable table;

    private Long selectedRoomId = null;
    private JTextField txtRoomCode;
    private JTextField txtFloor;
    private JTextField txtArea;
    private JTextField txtBaseRent;
    private JTextField txtMaxOccupants;
    private JComboBox<String> cboStatus;
    private JTextArea txtDescription;

    public RoomPanel(SocketClient socketClient) {
        this.controller = new RoomController(socketClient);
        initUI();
        loadRooms();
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

        left.add(UITheme.createLabel("Tim kiem:"));
        txtSearch = UITheme.createTextField(18);
        left.add(txtSearch);

        left.add(UITheme.createLabel("Trang thai:"));
        cboFilterStatus = new JComboBox<>(new String[] {
                "TAT CA", "AVAILABLE", "OCCUPIED", "MAINTENANCE", "INACTIVE"
        });
        cboFilterStatus.setFont(UITheme.FONT_BODY);
        left.add(cboFilterStatus);

        JButton btnSearch = UITheme.createPrimaryButton("Tim kiem");
        btnSearch.addActionListener(e -> searchRooms());
        left.add(btnSearch);

        JButton btnRefresh = UITheme.createSecondaryButton("Tai lai");
        btnRefresh.addActionListener(e -> {
            txtSearch.setText("");
            cboFilterStatus.setSelectedIndex(0);
            loadRooms();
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

        JLabel lblFormTitle = new JLabel("Thong tin phong tro");
        lblFormTitle.setFont(UITheme.FONT_SUBTITLE);
        lblFormTitle.setForeground(UITheme.TEXT_PRIMARY);
        card.add(lblFormTitle, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        txtRoomCode = UITheme.createTextField(15);
        txtFloor = UITheme.createTextField(15);
        txtArea = UITheme.createTextField(15);
        txtBaseRent = UITheme.createTextField(15);
        txtMaxOccupants = UITheme.createTextField(15);
        txtMaxOccupants.setText("2");
        cboStatus = new JComboBox<>(STATUS_OPTIONS);
        cboStatus.setFont(UITheme.FONT_BODY);

        txtDescription = new JTextArea(3, 15);
        txtDescription.setFont(UITheme.FONT_BODY);
        txtDescription.setLineWrap(true);
        txtDescription.setWrapStyleWord(true);
        JScrollPane descScroll = new JScrollPane(txtDescription);
        descScroll.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));

        int row = 0;
        row = addField(form, gbc, row, "Ma phong (*)", txtRoomCode);
        row = addField(form, gbc, row, "Tang", txtFloor);
        row = addField(form, gbc, row, "Dien tich (m2)", txtArea);
        row = addField(form, gbc, row, "Gia thue co ban (*)", txtBaseRent);
        row = addField(form, gbc, row, "So nguoi toi da (*)", txtMaxOccupants);
        row = addField(form, gbc, row, "Trang thai", cboStatus);
        addField(form, gbc, row, "Mo ta", descScroll);

        JPanel formWrapper = new JPanel(new BorderLayout());
        formWrapper.setBackground(UITheme.BG_CARD);
        formWrapper.add(form, BorderLayout.NORTH);
        card.add(new JScrollPane(formWrapper), BorderLayout.CENTER);

        // Nut thao tac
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

    private void loadRooms() {
        AsyncTask.run(
                this,
                controller::getAllRooms,
                this::renderTable,
                err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void searchRooms() {
        String keyword = txtSearch.getText();
        String status = String.valueOf(cboFilterStatus.getSelectedItem());
        AsyncTask.run(
                this,
                () -> controller.searchRooms(keyword, status),
                this::renderTable,
                err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void renderTable(List<Map<String, Object>> rooms) {
        tableModel.setRowCount(0);
        for (Map<String, Object> r : rooms) {
            tableModel.addRow(new Object[] {
                    r.get("roomId"),
                    r.get("roomCode"),
                    r.get("floor"),
                    r.get("areaM2"),
                    r.get("baseRent"),
                    r.get("maxOccupants"),
                    r.get("status"),
                    r.get("description")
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
        selectedRoomId = idObj != null ? Long.valueOf(String.valueOf(idObj)) : null;

        txtRoomCode.setText(str(tableModel.getValueAt(modelRow, 1)));
        txtFloor.setText(str(tableModel.getValueAt(modelRow, 2)));
        txtArea.setText(str(tableModel.getValueAt(modelRow, 3)));
        txtBaseRent.setText(str(tableModel.getValueAt(modelRow, 4)));
        txtMaxOccupants.setText(str(tableModel.getValueAt(modelRow, 5)));
        cboStatus.setSelectedItem(str(tableModel.getValueAt(modelRow, 6)));
        txtDescription.setText(str(tableModel.getValueAt(modelRow, 7)));
    }

    private Map<String, Object> collectFormData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("roomCode", txtRoomCode.getText().trim());
        data.put("floor", txtFloor.getText().trim().isEmpty() ? null : Integer.parseInt(txtFloor.getText().trim()));
        data.put("areaM2", txtArea.getText().trim().isEmpty() ? null : new BigDecimal(txtArea.getText().trim()));
        data.put("baseRent", new BigDecimal(txtBaseRent.getText().trim()));
        data.put("maxOccupants", Integer.parseInt(txtMaxOccupants.getText().trim()));
        data.put("status", String.valueOf(cboStatus.getSelectedItem()));
        data.put("description", txtDescription.getText().trim());
        return data;
    }

    private void handleAdd() {
        String err = controller.validate(
                txtRoomCode.getText(), txtFloor.getText(), txtArea.getText(),
                txtBaseRent.getText(), txtMaxOccupants.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Map<String, Object> data = collectFormData();
        AsyncTask.run(
                this,
                () -> controller.addRoom(data),
                msg -> {
                    DialogUtil.showInfo(this, msg);
                    clearForm();
                    loadRooms();
                },
                ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void handleUpdate() {
        if (selectedRoomId == null) {
            DialogUtil.showWarning(this, "Vui long chon mot phong trong bang de cap nhat.");
            return;
        }
        String err = controller.validate(
                txtRoomCode.getText(), txtFloor.getText(), txtArea.getText(),
                txtBaseRent.getText(), txtMaxOccupants.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Long id = selectedRoomId;
        Map<String, Object> data = collectFormData();
        AsyncTask.run(
                this,
                () -> controller.updateRoom(id, data),
                msg -> {
                    DialogUtil.showInfo(this, msg);
                    clearForm();
                    loadRooms();
                },
                ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void handleDelete() {
        if (selectedRoomId == null) {
            DialogUtil.showWarning(this, "Vui long chon mot phong trong bang de xoa.");
            return;
        }
        if (!DialogUtil.confirm(this, "Ban co chac muon xoa phong " + txtRoomCode.getText() + " khong?")) {
            return;
        }
        Long id = selectedRoomId;
        AsyncTask.run(
                this,
                () -> controller.deleteRoom(id),
                msg -> {
                    DialogUtil.showInfo(this, msg);
                    clearForm();
                    loadRooms();
                },
                ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private void clearForm() {
        selectedRoomId = null;
        table.clearSelection();
        txtRoomCode.setText("");
        txtFloor.setText("");
        txtArea.setText("");
        txtBaseRent.setText("");
        txtMaxOccupants.setText("2");
        cboStatus.setSelectedIndex(0);
        txtDescription.setText("");
    }

    private String str(Object val) {
        return val == null ? "" : String.valueOf(val);
    }
}