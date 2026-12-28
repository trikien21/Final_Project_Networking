package client.ui.admin;

import java.time.LocalDate;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

import client.controller.UtilityController;
import client.network.SocketClient;
import client.ui.common.AsyncTask;
import client.ui.common.DialogUtil;
import client.ui.common.TableUtil;
import client.ui.common.UITheme;

public class UtilityPanel extends JPanel {
    private final UtilityController controller;

    private DefaultTableModel readingModel;
    private JTextField txtMeterId, txtContractId, txtBillingMonth, txtReadingDate;
    private JComboBox<String> cboRateId;
    private JTextField txtPrevReading, txtCurrReading, txtUnitPrice;
    private JLabel lblPreviewAmount;

    private DefaultTableModel rateModel;
    private JComboBox<String> cboRateType;
    private JTextField txtRateUnit, txtRatePrice, txtEffectiveFrom;

    private DefaultTableModel meterModel;
    private JTextField txtMeterRoomId, txtMeterNumber, txtInstalledAt;
    private JComboBox<String> cboMeterType, cboMeterStatus;

    public UtilityPanel(SocketClient socketClient) {
        this.controller = new UtilityController(socketClient);
        initUI();
        AsyncTask.onShow(this, this::loadAll);
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setBackground(UITheme.BG_LIGHT);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(UITheme.FONT_BOLD);
        tabs.addTab("Ghi chỉ số", createReadingsTab());
        tabs.addTab("Đơn giá điện nước", createRatesTab());
        tabs.addTab("Đồng hồ theo phòng", createMetersTab());

        add(tabs, BorderLayout.CENTER);
    }

    private void loadAll() {
        loadReadings();
        loadRates();
        loadMeters();
    }

    private JPanel createReadingsTab() {
        JPanel root = new JPanel(new BorderLayout(16, 16));
        root.setBackground(UITheme.BG_LIGHT);
        root.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));

        readingModel = TableUtil.createReadOnlyModel(new String[] {
                "ID", "ID đồng hồ", "ID hợp đồng", "ID đơn giá", "Kỳ hóa đơn", "Ngày ghi",
                "Số cũ", "Số mới", "Tiêu thụ", "Đơn giá", "Thành tiền"
        });
        JTable tbl = new JTable(readingModel);
        TableUtil.styleTable(tbl);
        tbl.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tbl.getSelectedRow() >= 0) {
                int r = tbl.convertRowIndexToModel(tbl.getSelectedRow());
                txtMeterId.setText(str(readingModel.getValueAt(r, 1)));
                txtContractId.setText(str(readingModel.getValueAt(r, 2)));
                cboRateId.setSelectedItem(str(readingModel.getValueAt(r, 3)));
                txtBillingMonth.setText(str(readingModel.getValueAt(r, 4)));
                txtReadingDate.setText(str(readingModel.getValueAt(r, 5)));
                txtPrevReading.setText(str(readingModel.getValueAt(r, 6)));
                txtCurrReading.setText(str(readingModel.getValueAt(r, 7)));
                showRatePrice();
                lblPreviewAmount.setText("Tiêu thụ: " + str(readingModel.getValueAt(r, 8))
                        + "  •  Tiền: " + str(readingModel.getValueAt(r, 10)));
            }
        });
        JPanel tableCard = new JPanel(new BorderLayout());
        tableCard.setBackground(UITheme.BG_CARD);
        tableCard.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));
        tableCard.add(new JScrollPane(tbl), BorderLayout.CENTER);
        root.add(tableCard, BorderLayout.CENTER);

        // Form ghi chi so
        JPanel card = createFormContainer("Ghi chỉ số điện nước");
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = defaultGbc();

        txtMeterId = UITheme.createTextField(15);
        txtContractId = UITheme.createTextField(15);
        cboRateId = new JComboBox<>();
        txtBillingMonth = UITheme.createTextField(15);
        txtBillingMonth.setText(LocalDate.now().withDayOfMonth(1).toString());
        txtReadingDate = UITheme.createTextField(15);
        txtReadingDate.setText(LocalDate.now().toString());
        txtPrevReading = UITheme.createTextField(15);
        txtCurrReading = UITheme.createTextField(15);
        txtUnitPrice = UITheme.createTextField(15);
        txtUnitPrice.setEditable(false);
        cboRateId.addActionListener(e -> showRatePrice());

        lblPreviewAmount = new JLabel("Tạm tính: 0 đ");
        lblPreviewAmount.setFont(UITheme.FONT_BOLD);
        lblPreviewAmount.setForeground(UITheme.PRIMARY);

        int r = 0;
        r = addField(form, gbc, r, "ID đồng hồ (*)", txtMeterId);
        r = addField(form, gbc, r, "ID hợp đồng (*)", txtContractId);
        r = addField(form, gbc, r, "ID đơn giá (*)", cboRateId);
        r = addField(form, gbc, r, "Kỳ hóa đơn (yyyy-MM-01) (*)", txtBillingMonth);
        r = addField(form, gbc, r, "Ngày ghi (yyyy-MM-dd) (*)", txtReadingDate);
        r = addField(form, gbc, r, "Chỉ số cũ (*)", txtPrevReading);
        r = addField(form, gbc, r, "Chỉ số mới (*)", txtCurrReading);
        r = addField(form, gbc, r, "Đơn giá áp dụng (*)", txtUnitPrice);
        gbc.gridy = r;
        gbc.insets = new Insets(4, 0, 8, 0);
        form.add(lblPreviewAmount, gbc);

        card.add(wrapScroll(form), BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(2, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnCalc = UITheme.createPrimaryButton("Tính thử");
        btnCalc.addActionListener(e -> previewCalculation());

        JButton btnSave = UITheme.createSuccessButton("Lưu chỉ số");
        btnSave.addActionListener(e -> handleRecordReading());

        JButton btnReload = UITheme.createSecondaryButton("Tải lại");
        btnReload.addActionListener(e -> loadReadings());

        JButton btnClear = UITheme.createSecondaryButton("Nhập lại");
        btnClear.addActionListener(e -> {
            txtMeterId.setText("");
            txtContractId.setText("");
            cboRateId.setSelectedIndex(-1);
            txtPrevReading.setText("");
            txtCurrReading.setText("");
            txtUnitPrice.setText("");
            lblPreviewAmount.setText("Tạm tính: 0 đ");
        });

        actions.add(btnCalc);
        actions.add(btnSave);
        actions.add(btnReload);
        actions.add(btnClear);
        card.add(actions, BorderLayout.SOUTH);

        root.add(card, BorderLayout.EAST);
        return root;
    }

    private void previewCalculation() {
        try {
            BigDecimal prev = new BigDecimal(txtPrevReading.getText().trim());
            BigDecimal curr = new BigDecimal(txtCurrReading.getText().trim());
            BigDecimal price = new BigDecimal(txtUnitPrice.getText().trim());
            if (curr.compareTo(prev) < 0) {
                DialogUtil.showWarning(this, "Chỉ số mới không được nhỏ hơn chỉ số cũ.");
                return;
            }
            BigDecimal cons = curr.subtract(prev);
            BigDecimal amt = cons.multiply(price).setScale(2, RoundingMode.HALF_UP);
            lblPreviewAmount.setText("Tiêu thụ: " + cons + "  •  Tiền: " + amt);
        } catch (Exception e) {
            DialogUtil.showWarning(this, "Nhập đúng chỉ số cũ, chỉ số mới và đơn giá để tính thử.");
        }
    }

    private void loadReadings() {
        AsyncTask.run(this, controller::getAllReadings, list -> {
            readingModel.setRowCount(0);
            for (Map<String, Object> m : list) {
                readingModel.addRow(new Object[] {
                        m.get("readingId"), m.get("meterId"), m.get("contractId"), m.get("rateId"),
                        m.get("billingMonth"), m.get("readingDate"), m.get("previousReading"),
                        m.get("currentReading"), m.get("consumption"), m.get("unitPrice"), m.get("amount")
                });
            }
        }, err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void handleRecordReading() {
        String err = controller.validateReading(
                txtMeterId.getText(), txtContractId.getText(), str(cboRateId.getSelectedItem()),
                txtBillingMonth.getText(), txtReadingDate.getText(),
                txtPrevReading.getText(), txtCurrReading.getText(), txtUnitPrice.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("meterId", Long.parseLong(txtMeterId.getText().trim()));
        data.put("contractId", Long.parseLong(txtContractId.getText().trim()));
        data.put("rateId", Long.parseLong(str(cboRateId.getSelectedItem())));
        data.put("billingMonth", txtBillingMonth.getText().trim());
        data.put("readingDate", txtReadingDate.getText().trim());
        data.put("previousReading", new BigDecimal(txtPrevReading.getText().trim()));
        data.put("currentReading", new BigDecimal(txtCurrReading.getText().trim()));
        data.put("unitPrice", new BigDecimal(txtUnitPrice.getText().trim()));

        AsyncTask.run(this, () -> controller.recordReading(data), msg -> {
            DialogUtil.showInfo(this, msg);
            loadReadings();
        }, ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private JPanel createRatesTab() {
        JPanel root = new JPanel(new BorderLayout(16, 16));
        root.setBackground(UITheme.BG_LIGHT);
        root.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));

        rateModel = TableUtil.createReadOnlyModel(new String[] {
                "ID đơn giá", "Loại dịch vụ", "Đơn vị", "Đơn giá", "Ngày áp dụng"
        });
        JTable tbl = new JTable(rateModel);
        TableUtil.styleTable(tbl);
        tbl.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tbl.getSelectedRow() >= 0) {
                int r = tbl.convertRowIndexToModel(tbl.getSelectedRow());
                cboRateType.setSelectedItem(str(rateModel.getValueAt(r, 1)));
                txtRateUnit.setText(str(rateModel.getValueAt(r, 2)));
                txtRatePrice.setText(str(rateModel.getValueAt(r, 3)));
                txtEffectiveFrom.setText(str(rateModel.getValueAt(r, 4)));
            }
        });

        JPanel tableCard = new JPanel(new BorderLayout());
        tableCard.setBackground(UITheme.BG_CARD);
        tableCard.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));
        tableCard.add(new JScrollPane(tbl), BorderLayout.CENTER);
        root.add(tableCard, BorderLayout.CENTER);

        JPanel card = createFormContainer("Thêm đơn giá mới");
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = defaultGbc();

        cboRateType = UITheme.comboBox(new String[] { "ELECTRICITY", "WATER" });
        txtRateUnit = UITheme.createTextField(15);
        txtRateUnit.setText("kWh");
        txtRatePrice = UITheme.createTextField(15);
        txtEffectiveFrom = UITheme.createTextField(15);
        txtEffectiveFrom.setText(LocalDate.now().withDayOfMonth(1).toString());

        cboRateType.addActionListener(e -> {
            String t = String.valueOf(cboRateType.getSelectedItem());
            txtRateUnit.setText("ELECTRICITY".equals(t) ? "kWh" : "m3");
        });

        int r = 0;
        r = addField(form, gbc, r, "Loại dịch vụ", cboRateType);
        r = addField(form, gbc, r, "Đơn vị (*)", txtRateUnit);
        r = addField(form, gbc, r, "Đơn giá (*)", txtRatePrice);
        addField(form, gbc, r, "Ngày áp dụng (yyyy-MM-dd) (*)", txtEffectiveFrom);

        card.add(wrapScroll(form), BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(1, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnAdd = UITheme.createSuccessButton("Thêm đơn giá");
        btnAdd.addActionListener(e -> handleAddRate());

        JButton btnReload = UITheme.createSecondaryButton("Tải lại");
        btnReload.addActionListener(e -> loadRates());

        actions.add(btnAdd);
        actions.add(btnReload);
        card.add(actions, BorderLayout.SOUTH);

        root.add(card, BorderLayout.EAST);
        return root;
    }

    private void showRatePrice() {
        int row = cboRateId.getSelectedIndex();
        txtUnitPrice.setText(row < 0 ? "" : str(rateModel.getValueAt(row, 3)));
        lblPreviewAmount.setText("Tạm tính: 0 đ");
    }

    private void loadRates() {
        AsyncTask.run(this, controller::getAllRates, list -> {
            Object selected = cboRateId.getSelectedItem();
            cboRateId.removeAllItems();
            rateModel.setRowCount(0);
            for (Map<String, Object> m : list) {
                rateModel.addRow(new Object[] {
                        m.get("rateId"), m.get("utilityType"), m.get("unit"),
                        m.get("pricePerUnit"), m.get("effectiveFrom")
                });
                cboRateId.addItem(str(m.get("rateId")));
            }
            cboRateId.setSelectedIndex(-1);
            cboRateId.setSelectedItem(selected);
        }, err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void handleAddRate() {
        String err = controller.validateRate(
                txtRateUnit.getText(), txtRatePrice.getText(), txtEffectiveFrom.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("utilityType", String.valueOf(cboRateType.getSelectedItem()));
        data.put("unit", txtRateUnit.getText().trim());
        data.put("pricePerUnit", new BigDecimal(txtRatePrice.getText().trim()));
        data.put("effectiveFrom", txtEffectiveFrom.getText().trim());

        AsyncTask.run(this, () -> controller.addRate(data), msg -> {
            DialogUtil.showInfo(this, msg);
            txtRatePrice.setText("");
            loadRates();
        }, ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    // ==================== TAB 3: DONG HO ====================

    private JPanel createMetersTab() {
        JPanel root = new JPanel(new BorderLayout(16, 16));
        root.setBackground(UITheme.BG_LIGHT);
        root.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));

        meterModel = TableUtil.createReadOnlyModel(new String[] {
                "ID đồng hồ", "ID phòng", "Loại", "Số sê-ri", "Ngày lắp", "Trạng thái"
        });
        JTable tbl = new JTable(meterModel);
        TableUtil.styleTable(tbl);
        tbl.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tbl.getSelectedRow() >= 0) {
                int r = tbl.convertRowIndexToModel(tbl.getSelectedRow());
                txtMeterRoomId.setText(str(meterModel.getValueAt(r, 1)));
                cboMeterType.setSelectedItem(str(meterModel.getValueAt(r, 2)));
                txtMeterNumber.setText(str(meterModel.getValueAt(r, 3)));
                txtInstalledAt.setText(str(meterModel.getValueAt(r, 4)));
                cboMeterStatus.setSelectedItem(str(meterModel.getValueAt(r, 5)));
            }
        });

        JPanel tableCard = new JPanel(new BorderLayout());
        tableCard.setBackground(UITheme.BG_CARD);
        tableCard.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));
        tableCard.add(new JScrollPane(tbl), BorderLayout.CENTER);
        root.add(tableCard, BorderLayout.CENTER);

        JPanel card = createFormContainer("Thêm đồng hồ");
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = defaultGbc();

        txtMeterRoomId = UITheme.createTextField(15);
        cboMeterType = UITheme.comboBox(new String[] { "ELECTRICITY", "WATER" });
        txtMeterNumber = UITheme.createTextField(15);
        txtInstalledAt = UITheme.createTextField(15);
        txtInstalledAt.setText(LocalDate.now().toString());
        cboMeterStatus = UITheme.comboBox(new String[] { "ACTIVE", "INACTIVE" });

        int r = 0;
        r = addField(form, gbc, r, "ID phòng (*)", txtMeterRoomId);
        r = addField(form, gbc, r, "Loại đồng hồ", cboMeterType);
        r = addField(form, gbc, r, "Số sê-ri đồng hồ (*)", txtMeterNumber);
        r = addField(form, gbc, r, "Ngày lắp (yyyy-MM-dd) (*)", txtInstalledAt);
        addField(form, gbc, r, "Trạng thái", cboMeterStatus);

        card.add(wrapScroll(form), BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(1, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnAdd = UITheme.createSuccessButton("Thêm đồng hồ");
        btnAdd.addActionListener(e -> handleAddMeter());

        JButton btnReload = UITheme.createSecondaryButton("Tải lại");
        btnReload.addActionListener(e -> loadMeters());

        actions.add(btnAdd);
        actions.add(btnReload);
        card.add(actions, BorderLayout.SOUTH);

        root.add(card, BorderLayout.EAST);
        return root;
    }

    private void loadMeters() {
        AsyncTask.run(this, controller::getAllMeters, list -> {
            meterModel.setRowCount(0);
            for (Map<String, Object> m : list) {
                meterModel.addRow(new Object[] {
                        m.get("meterId"), m.get("roomId"), m.get("utilityType"),
                        m.get("meterNumber"), m.get("installedAt"), m.get("status")
                });
            }
        }, err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void handleAddMeter() {
        String err = controller.validateMeter(
                txtMeterRoomId.getText(), txtMeterNumber.getText(), txtInstalledAt.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("roomId", Long.parseLong(txtMeterRoomId.getText().trim()));
        data.put("utilityType", String.valueOf(cboMeterType.getSelectedItem()));
        data.put("meterNumber", txtMeterNumber.getText().trim());
        data.put("installedAt", txtInstalledAt.getText().trim());
        data.put("status", String.valueOf(cboMeterStatus.getSelectedItem()));

        AsyncTask.run(this, () -> controller.addMeter(data), msg -> {
            DialogUtil.showInfo(this, msg);
            txtMeterNumber.setText("");
            loadMeters();
        }, ex -> DialogUtil.showError(this, ex.getMessage()));
    }

    private JPanel createFormContainer(String title) {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setPreferredSize(new Dimension(330, 0));
        card.setBackground(UITheme.BG_CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)));
        JLabel lbl = new JLabel(title);
        lbl.setFont(UITheme.FONT_SUBTITLE);
        lbl.setForeground(UITheme.TEXT_PRIMARY);
        card.add(lbl, BorderLayout.NORTH);
        return card;
    }

    private GridBagConstraints defaultGbc() {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;
        return gbc;
    }

    private JScrollPane wrapScroll(JPanel form) {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(UITheme.BG_CARD);
        wrapper.add(form, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(wrapper);
        scroll.setBorder(null);
        return scroll;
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

    private String str(Object val) {
        return val == null ? "" : String.valueOf(val);
    }
}
