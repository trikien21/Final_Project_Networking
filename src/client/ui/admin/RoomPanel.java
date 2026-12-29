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

import client.controller.RoomController;
import client.network.SocketClient;
import client.ui.common.AsyncTask;
import client.ui.common.DialogUtil;
import client.ui.common.TableUtil;
import client.ui.common.UITheme;

public class RoomPanel extends JPanel {
    private static final String[] COLUMNS = {
            "ID", "Mã phòng", "Tầng", "Diện tích (m²)", "Giá thuê", "Tối đa", "Trạng thái", "Mô tả"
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
        AsyncTask.onShow(this, this::loadRooms);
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
                "TAT CA", "AVAILABLE", "OCCUPIED", "MAINTENANCE", "INACTIVE"
        });
        return TableUtil.searchBar("Tìm kiếm", txtSearch, cboFilterStatus,
                this::searchRooms, this::loadRooms);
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
        FormPanel card = new FormPanel("Thông tin phòng trọ");

        txtRoomCode = UITheme.createTextField(15);
        txtFloor = UITheme.createTextField(15);
        txtArea = UITheme.createTextField(15);
        txtBaseRent = UITheme.createTextField(15);
        txtMaxOccupants = UITheme.createTextField(15);
        txtMaxOccupants.setText("2");
        cboStatus = UITheme.comboBox(STATUS_OPTIONS);

        card.addField("Mã phòng (*)", txtRoomCode);
        card.addField("Tầng", txtFloor);
        card.addField("Diện tích (m²)", txtArea);
        card.addField("Giá thuê cơ bản (*)", txtBaseRent);
        card.addField("Số người tối đa (*)", txtMaxOccupants);
        card.addField("Trạng thái", cboStatus);
        txtDescription = card.addTextArea("Mô tả", 3);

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
            DialogUtil.showWarning(this, "Chọn phòng cần cập nhật.");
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
            DialogUtil.showWarning(this, "Chọn phòng cần xóa.");
            return;
        }
        if (!DialogUtil.confirm(this, "Bạn muốn xóa phòng " + txtRoomCode.getText() + " không?")) {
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
}
