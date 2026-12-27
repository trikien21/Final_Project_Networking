package client.ui.admin;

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
    private JTextField txtMeterId, txtContractId, txtRateId, txtBillingMonth, txtReadingDate;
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
        loadAll();
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setBackground(UITheme.BG_LIGHT);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(UITheme.FONT_BOLD);
        tabs.addTab("Ghi chi so ky", createReadingsTab());
        tabs.addTab("Don gia dien/nuoc", createRatesTab());
        tabs.addTab("Dong ho theo phong", createMetersTab());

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
                "ID", "Meter ID", "HD ID", "Rate ID", "Ky HD", "Ngay ghi",
                "So cu", "So moi", "San luong", "Don gia", "Thanh tien"
        });
        JTable tbl = new JTable(readingModel);
        TableUtil.styleTable(tbl);
        tbl.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tbl.getSelectedRow() >= 0) {
                int r = tbl.convertRowIndexToModel(tbl.getSelectedRow());
                txtMeterId.setText(str(readingModel.getValueAt(r, 1)));
                txtContractId.setText(str(readingModel.getValueAt(r, 2)));
                txtRateId.setText(str(readingModel.getValueAt(r, 3)));
                txtBillingMonth.setText(str(readingModel.getValueAt(r, 4)));
                txtReadingDate.setText(str(readingModel.getValueAt(r, 5)));
                txtPrevReading.setText(str(readingModel.getValueAt(r, 6)));
                txtCurrReading.setText(str(readingModel.getValueAt(r, 7)));
                txtUnitPrice.setText(str(readingModel.getValueAt(r, 9)));
                lblPreviewAmount.setText("San luong: " + str(readingModel.getValueAt(r, 8))
                        + " | Tien: " + str(readingModel.getValueAt(r, 10)));
            }
        });
        JPanel tableCard = new JPanel(new BorderLayout());
        tableCard.setBackground(UITheme.BG_CARD);
        tableCard.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));
        tableCard.add(new JScrollPane(tbl), BorderLayout.CENTER);
        root.add(tableCard, BorderLayout.CENTER);

        // Form ghi chi so
        JPanel card = createFormContainer("Ghi chi so dien/nuoc");
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = defaultGbc();

        txtMeterId = UITheme.createTextField(15);
        txtContractId = UITheme.createTextField(15);
        txtRateId = UITheme.createTextField(15);
        txtBillingMonth = UITheme.createTextField(15);
        txtBillingMonth.setText("2026-12-01");
        txtReadingDate = UITheme.createTextField(15);
        txtReadingDate.setText("2026-12-27");
        txtPrevReading = UITheme.createTextField(15);
        txtCurrReading = UITheme.createTextField(15);
        txtUnitPrice = UITheme.createTextField(15);

        lblPreviewAmount = new JLabel("Tam tinh: 0 VND");
        lblPreviewAmount.setFont(UITheme.FONT_BOLD);
        lblPreviewAmount.setForeground(UITheme.PRIMARY);

        int r = 0;
        r = addField(form, gbc, r, "ID Dong ho (*)", txtMeterId);
        r = addField(form, gbc, r, "ID Hop dong (*)", txtContractId);
        r = addField(form, gbc, r, "ID Don gia (*)", txtRateId);
        r = addField(form, gbc, r, "Ky hoa don (yyyy-MM-01) (*)", txtBillingMonth);
        r = addField(form, gbc, r, "Ngay ghi (yyyy-MM-dd) (*)", txtReadingDate);
        r = addField(form, gbc, r, "Chi so cu (*)", txtPrevReading);
        r = addField(form, gbc, r, "Chi so moi (*)", txtCurrReading);
        r = addField(form, gbc, r, "Don gia ap dung (*)", txtUnitPrice);
        gbc.gridy = r;
        gbc.insets = new Insets(4, 0, 8, 0);
        form.add(lblPreviewAmount, gbc);

        card.add(wrapScroll(form), BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(2, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnCalc = UITheme.createPrimaryButton("Tinh thu");
        btnCalc.addActionListener(e -> previewCalculation());

        JButton btnSave = UITheme.createSuccessButton("Luu chi so");
        btnSave.addActionListener(e -> handleRecordReading());

        JButton btnReload = UITheme.createSecondaryButton("Tai lai");
        btnReload.addActionListener(e -> loadReadings());

        JButton btnClear = UITheme.createSecondaryButton("Xoa form");
        btnClear.addActionListener(e -> {
            txtMeterId.setText("");
            txtContractId.setText("");
            txtRateId.setText("");
            txtPrevReading.setText("");
            txtCurrReading.setText("");
            txtUnitPrice.setText("");
            lblPreviewAmount.setText("Tam tinh: 0 VND");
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
                DialogUtil.showWarning(this, "Chi so moi khong duoc nho hon chi so cu.");
                return;
            }
            BigDecimal cons = curr.subtract(prev);
            BigDecimal amt = cons.multiply(price).setScale(2, RoundingMode.HALF_UP);
            lblPreviewAmount.setText("San luong: " + cons + " | Tien: " + amt);
        } catch (Exception e) {
            DialogUtil.showWarning(this, "Vui long nhap dung so cu, so moi va don gia de tinh thu.");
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
                txtMeterId.getText(), txtContractId.getText(), txtRateId.getText(),
                txtBillingMonth.getText(), txtReadingDate.getText(),
                txtPrevReading.getText(), txtCurrReading.getText(), txtUnitPrice.getText());
        if (err != null) {
            DialogUtil.showWarning(this, err);
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("meterId", Long.parseLong(txtMeterId.getText().trim()));
        data.put("contractId", Long.parseLong(txtContractId.getText().trim()));
        data.put("rateId", Long.parseLong(txtRateId.getText().trim()));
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
                "Rate ID", "Loai dich vu", "Don vi", "Don gia", "Ngay ap dung"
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

        JPanel card = createFormContainer("Them don gia moi");
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = defaultGbc();

        cboRateType = new JComboBox<>(new String[] { "ELECTRICITY", "WATER" });
        cboRateType.setFont(UITheme.FONT_BODY);
        txtRateUnit = UITheme.createTextField(15);
        txtRateUnit.setText("kWh");
        txtRatePrice = UITheme.createTextField(15);
        txtEffectiveFrom = UITheme.createTextField(15);
        txtEffectiveFrom.setText("2026-12-01");

        cboRateType.addActionListener(e -> {
            String t = String.valueOf(cboRateType.getSelectedItem());
            txtRateUnit.setText("ELECTRICITY".equals(t) ? "kWh" : "m3");
        });

        int r = 0;
        r = addField(form, gbc, r, "Loai dich vu", cboRateType);
        r = addField(form, gbc, r, "Don vi (*)", txtRateUnit);
        r = addField(form, gbc, r, "Don gia (*)", txtRatePrice);
        addField(form, gbc, r, "Ngay ap dung (yyyy-MM-dd) (*)", txtEffectiveFrom);

        card.add(wrapScroll(form), BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(1, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnAdd = UITheme.createSuccessButton("Them don gia");
        btnAdd.addActionListener(e -> handleAddRate());

        JButton btnReload = UITheme.createSecondaryButton("Tai lai");
        btnReload.addActionListener(e -> loadRates());

        actions.add(btnAdd);
        actions.add(btnReload);
        card.add(actions, BorderLayout.SOUTH);

        root.add(card, BorderLayout.EAST);
        return root;
    }

    private void loadRates() {
        AsyncTask.run(this, controller::getAllRates, list -> {
            rateModel.setRowCount(0);
            for (Map<String, Object> m : list) {
                rateModel.addRow(new Object[] {
                        m.get("rateId"), m.get("utilityType"), m.get("unit"),
                        m.get("pricePerUnit"), m.get("effectiveFrom")
                });
            }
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
                "Meter ID", "Room ID", "Loai", "So seri", "Ngay lap", "Trang thai"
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

        JPanel card = createFormContainer("Them dong ho phong");
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = defaultGbc();

        txtMeterRoomId = UITheme.createTextField(15);
        cboMeterType = new JComboBox<>(new String[] { "ELECTRICITY", "WATER" });
        cboMeterType.setFont(UITheme.FONT_BODY);
        txtMeterNumber = UITheme.createTextField(15);
        txtInstalledAt = UITheme.createTextField(15);
        txtInstalledAt.setText("2026-12-01");
        cboMeterStatus = new JComboBox<>(new String[] { "ACTIVE", "INACTIVE" });
        cboMeterStatus.setFont(UITheme.FONT_BODY);

        int r = 0;
        r = addField(form, gbc, r, "ID Phong (*)", txtMeterRoomId);
        r = addField(form, gbc, r, "Loai dong ho", cboMeterType);
        r = addField(form, gbc, r, "So seri dong ho (*)", txtMeterNumber);
        r = addField(form, gbc, r, "Ngay lap (yyyy-MM-dd) (*)", txtInstalledAt);
        addField(form, gbc, r, "Trang thai", cboMeterStatus);

        card.add(wrapScroll(form), BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(1, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);

        JButton btnAdd = UITheme.createSuccessButton("Them dong ho");
        btnAdd.addActionListener(e -> handleAddMeter());

        JButton btnReload = UITheme.createSecondaryButton("Tai lai");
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