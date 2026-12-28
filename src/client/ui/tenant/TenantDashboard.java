package client.ui.tenant;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;

import client.controller.LoginController;
import client.controller.NotificationController;
import client.controller.TenantPortalController;
import client.network.SessionManager;
import client.network.SocketClient;
import client.ui.common.AsyncTask;
import client.ui.common.DialogUtil;
import client.ui.common.TableUtil;
import client.ui.common.UITheme;
import client.ui.login.LoginFrame;

public class TenantDashboard extends JFrame {
    private final SocketClient socketClient;
    private final LoginController loginController;
    private final TenantPortalController portalController;
    private final NotificationController notificationController;

    private CardLayout cardLayout;
    private JPanel contentPanel;
    private JLabel lblPageTitle;
    private final JLabel reminder = new JLabel();
    private final Map<String, JButton> menuButtons = new LinkedHashMap<>();
    private String activeKey = "MY_ROOM";

    // Profile labels
    private JLabel lblFullName, lblNationalId, lblPhone, lblEmail;
    private JLabel lblRoomCode, lblFloorArea, lblMonthlyRent, lblContractInfo;

    // Tables
    private DefaultTableModel contractModel;
    private DefaultTableModel invoiceModel;
    private DefaultTableModel invoiceDetailModel;
    private DefaultTableModel paymentModel;
    private DefaultTableModel notiModel;
    private JTextArea txtNotiContent;
    private Long selectedNotiId = null;

    public TenantDashboard(SocketClient socketClient) {
        this.socketClient = socketClient;
        this.loginController = new LoginController(socketClient);
        this.portalController = new TenantPortalController(socketClient);
        this.notificationController = new NotificationController(socketClient);
        initUI();
    }

    private void initUI() {
        setTitle("Quản lý nhà trọ - Người thuê");
        setSize(1120, 700);
        setMinimumSize(new Dimension(960, 600));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        add(createSidebar(), BorderLayout.WEST);

        JPanel mainArea = new JPanel(new BorderLayout());
        mainArea.setBackground(UITheme.BG_LIGHT);
        mainArea.add(createHeaderBar(), BorderLayout.NORTH);

        cardLayout = new CardLayout();
        contentPanel = new JPanel(cardLayout);
        contentPanel.setBackground(UITheme.BG_LIGHT);
        contentPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        contentPanel.add(createProfilePanel(), "MY_ROOM");
        contentPanel.add(createContractsPanel(), "MY_CONTRACTS");
        contentPanel.add(createInvoicesPanel(), "MY_INVOICES");
        contentPanel.add(createPaymentsPanel(), "MY_PAYMENTS");
        contentPanel.add(createNotificationsPanel(), "MY_NOTIFICATIONS");

        mainArea.add(contentPanel, BorderLayout.CENTER);
        reminder.setForeground(UITheme.DANGER);
        reminder.setBorder(BorderFactory.createEmptyBorder(0, 20, 12, 10));
        mainArea.add(reminder, BorderLayout.SOUTH);
        add(mainArea, BorderLayout.CENTER);

        switchSection("MY_ROOM", "Phòng và hồ sơ của tôi");
    }

    // ==================== 5 MAN HINH CONG NGUOI THUE ====================

    private JPanel createProfilePanel() {
        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(UITheme.BG_LIGHT);

        JPanel cards = new JPanel(new GridLayout(1, 2, 16, 0));
        cards.setBackground(UITheme.BG_LIGHT);

        lblFullName = new JLabel("-");
        lblNationalId = new JLabel("-");
        lblPhone = new JLabel("-");
        lblEmail = new JLabel("-");
        cards.add(createInfoCard("Hồ sơ cá nhân", new String[]{
            "Họ và tên: ", "Số CCCD: ", "Điện thoại: ", "Email: "
        }, new JLabel[]{lblFullName, lblNationalId, lblPhone, lblEmail}));

        lblRoomCode = new JLabel("-");
        lblFloorArea = new JLabel("-");
        lblMonthlyRent = new JLabel("-");
        lblContractInfo = new JLabel("-");
        cards.add(createInfoCard("Phòng đang thuê", new String[]{
            "Mã phòng: ", "Tầng và diện tích: ", "Giá thuê mỗi tháng: ", "Hợp đồng hiện tại: "
        }, new JLabel[]{lblRoomCode, lblFloorArea, lblMonthlyRent, lblContractInfo}));

        root.add(cards, BorderLayout.NORTH);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bar.setBackground(UITheme.BG_LIGHT);
        JButton btnReload = UITheme.createPrimaryButton("Tải lại thông tin");
        btnReload.addActionListener(e -> {
            loadProfile();
            loadInvoices();
        });
        bar.add(btnReload);
        root.add(bar, BorderLayout.CENTER);

        return root;
    }

    private JPanel createInfoCard(String title, String[] labels, JLabel[] values) {
        JPanel card = new JPanel(new BorderLayout(0, 14));
        card.setBackground(UITheme.BG_CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(20, 20, 20, 20)
        ));

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(UITheme.FONT_SUBTITLE);
        lblTitle.setForeground(UITheme.PRIMARY);
        card.add(lblTitle, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(labels.length * 2, 1, 0, 5));
        grid.setBackground(UITheme.BG_CARD);
        for (int i = 0; i < labels.length; i++) {
            JLabel k = UITheme.createLabel(labels[i]);
            k.setForeground(UITheme.TEXT_MUTED);
            values[i].setFont(UITheme.FONT_BOLD);
            values[i].setForeground(UITheme.TEXT_PRIMARY);
            grid.add(k);
            grid.add(values[i]);
        }
        card.add(grid, BorderLayout.CENTER);
        return card;
    }

    private JPanel createContractsPanel() {
        contractModel = TableUtil.createReadOnlyModel(new String[]{
            "Mã hợp đồng", "Phòng", "Ngày bắt đầu", "Ngày kết thúc", "Tiền thuê", "Tiền cọc", "Ngày thu", "Trạng thái"
        });
        return createSimpleTableTab(contractModel, "Tải lại hợp đồng", this::loadContracts);
    }

    private JPanel createInvoicesPanel() {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(UITheme.BG_LIGHT);

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        topBar.setBackground(UITheme.BG_LIGHT);
        JButton btnReload = UITheme.createPrimaryButton("Tải lại hóa đơn");
        btnReload.addActionListener(e -> loadInvoices());
        topBar.add(btnReload);
        root.add(topBar, BorderLayout.NORTH);

        invoiceModel = TableUtil.createReadOnlyModel(new String[]{
            "ID", "Mã hóa đơn", "Kỳ hóa đơn", "Ngày phát hành", "Hạn thanh toán", "Tổng tiền", "Đã trả", "Còn nợ", "Trạng thái"
        });
        JTable tblInv = new JTable(invoiceModel);
        TableUtil.styleTable(tblInv);

        invoiceDetailModel = TableUtil.createReadOnlyModel(new String[]{
            "Loại", "Diễn giải", "Số lượng", "Đơn vị", "Đơn giá", "Thành tiền"
        });
        JTable tblDetail = new JTable(invoiceDetailModel);
        TableUtil.styleTable(tblDetail);

        tblInv.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tblInv.getSelectedRow() >= 0) {
                int r = tblInv.convertRowIndexToModel(tblInv.getSelectedRow());
                Object idObj = invoiceModel.getValueAt(r, 0);
                if (idObj != null) {
                    Long invId = Long.valueOf(String.valueOf(idObj));
                    AsyncTask.run(this, () -> portalController.getMyInvoiceDetails(invId), details -> {
                        invoiceDetailModel.setRowCount(0);
                        for (Map<String, Object> d : details) {
                            invoiceDetailModel.addRow(new Object[]{
                                d.get("itemType"), d.get("description"), d.get("quantity"),
                                d.get("unit"), d.get("unitPrice"), d.get("lineTotal")
                            });
                        }
                    }, err -> DialogUtil.showError(this, err.getMessage()));
                }
            }
        });

        JPanel topCard = new JPanel(new BorderLayout());
        topCard.setBackground(UITheme.BG_CARD);
        topCard.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));
        topCard.add(new JScrollPane(tblInv), BorderLayout.CENTER);

        JPanel bottomCard = new JPanel(new BorderLayout(0, 6));
        bottomCard.setBackground(UITheme.BG_CARD);
        bottomCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));
        JLabel lbl = new JLabel("Chi tiết hóa đơn đang chọn");
        lbl.setFont(UITheme.FONT_BOLD);
        bottomCard.add(lbl, BorderLayout.NORTH);
        bottomCard.add(new JScrollPane(tblDetail), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topCard, bottomCard);
        split.setResizeWeight(0.6);
        split.setDividerSize(8);
        split.setBorder(null);
        root.add(split, BorderLayout.CENTER);
        return root;
    }

    private JPanel createPaymentsPanel() {
        paymentModel = TableUtil.createReadOnlyModel(new String[]{
            "Mã giao dịch", "ID hóa đơn", "Số tiền", "Phương thức", "Mã tham chiếu", "Thời gian", "Trạng thái", "Ghi chú"
        });
        return createSimpleTableTab(paymentModel, "Tải lại lịch sử thanh toán", this::loadPayments);
    }

    private JPanel createNotificationsPanel() {
        JPanel root = new JPanel(new BorderLayout(16, 12));
        root.setBackground(UITheme.BG_LIGHT);

        notiModel = TableUtil.createReadOnlyModel(new String[]{
            "ID", "Loại", "Tiêu đề", "Gửi lúc", "Đã đọc lúc"
        });
        JTable tbl = new JTable(notiModel);
        TableUtil.styleTable(tbl);

        JPanel tableCard = new JPanel(new BorderLayout());
        tableCard.setBackground(UITheme.BG_CARD);
        tableCard.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));
        tableCard.add(new JScrollPane(tbl), BorderLayout.CENTER);
        root.add(tableCard, BorderLayout.CENTER);

        JPanel detailCard = new JPanel(new BorderLayout(0, 12));
        detailCard.setPreferredSize(new Dimension(320, 0));
        detailCard.setBackground(UITheme.BG_CARD);
        detailCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)
        ));

        JLabel lbl = new JLabel("Nội dung thông báo");
        lbl.setFont(UITheme.FONT_SUBTITLE);
        detailCard.add(lbl, BorderLayout.NORTH);

        txtNotiContent = new JTextArea();
        txtNotiContent.setEditable(false);
        txtNotiContent.setFont(UITheme.FONT_BODY);
        txtNotiContent.setLineWrap(true);
        txtNotiContent.setWrapStyleWord(true);
        detailCard.add(new JScrollPane(txtNotiContent), BorderLayout.CENTER);

        JPanel btns = new JPanel(new GridLayout(1, 2, 8, 0));
        btns.setBackground(UITheme.BG_CARD);

        JButton btnRead = UITheme.createSuccessButton("Đánh dấu đã đọc");
        btnRead.addActionListener(e -> {
            if (selectedNotiId == null) {
                DialogUtil.showWarning(this, "Chọn một thông báo.");
                return;
            }
            Long id = selectedNotiId;
            AsyncTask.run(this, () -> notificationController.markAsRead(id), msg -> {
                DialogUtil.showInfo(this, msg);
                loadNotifications();
            }, err -> DialogUtil.showError(this, err.getMessage()));
        });

        JButton btnReload = UITheme.createSecondaryButton("Tải lại");
        btnReload.addActionListener(e -> loadNotifications());

        btns.add(btnRead);
        btns.add(btnReload);
        detailCard.add(btns, BorderLayout.SOUTH);

        tbl.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tbl.getSelectedRow() >= 0) {
                int r = tbl.convertRowIndexToModel(tbl.getSelectedRow());
                Object idObj = notiModel.getValueAt(r, 0);
                selectedNotiId = idObj != null ? Long.valueOf(String.valueOf(idObj)) : null;
                loadSelectedNotiContent(selectedNotiId);
            }
        });

        root.add(detailCard, BorderLayout.EAST);
        return root;
    }

    private JPanel createSimpleTableTab(DefaultTableModel model, String btnText, Runnable onReload) {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(UITheme.BG_LIGHT);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bar.setBackground(UITheme.BG_LIGHT);
        JButton btn = UITheme.createPrimaryButton(btnText);
        btn.addActionListener(e -> onReload.run());
        bar.add(btn);
        root.add(bar, BorderLayout.NORTH);

        JTable tbl = new JTable(model);
        TableUtil.styleTable(tbl);
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(UITheme.BG_CARD);
        card.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));
        card.add(new JScrollPane(tbl), BorderLayout.CENTER);
        root.add(card, BorderLayout.CENTER);
        return root;
    }

    // ==================== TAI DU LIEU ====================

    private void loadProfile() {
        AsyncTask.run(this, portalController::getMyProfile, p -> {
            lblFullName.setText(str(p.get("fullName")));
            lblNationalId.setText(str(p.get("nationalId")));
            lblPhone.setText(str(p.get("phone")));
            lblEmail.setText(str(p.get("email")));
            lblRoomCode.setText(str(p.get("roomCode")));
            lblFloorArea.setText("Tầng " + str(p.get("floor")) + " | " + str(p.get("areaM2")) + " m²");
            lblMonthlyRent.setText(str(p.get("monthlyRent")) + " đ");
            String status = client.Vietnamese.label(p.get("contractStatus"));
            String code = str(p.get("contractCode"));
            lblContractInfo.setText(status.isEmpty() ? code : code + " (" + status + ")");
        }, err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void loadContracts() {
        AsyncTask.run(this, portalController::getMyContracts, list -> {
            contractModel.setRowCount(0);
            for (Map<String, Object> c : list) {
                contractModel.addRow(new Object[]{
                    c.get("contractCode"), c.get("roomCode"), c.get("startDate"), c.get("endDate"),
                    c.get("monthlyRent"), c.get("depositAmount"), c.get("paymentDueDay"), c.get("status")
                });
            }
        }, err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void loadInvoices() {
        AsyncTask.run(this, portalController::getMyInvoices, list -> {
            reminder.setText(TenantPortalController.paymentReminder(list, java.time.LocalDate.now()));
            invoiceModel.setRowCount(0);
            invoiceDetailModel.setRowCount(0);
            for (Map<String, Object> i : list) {
                invoiceModel.addRow(new Object[]{
                    i.get("invoiceId"), i.get("invoiceCode"), i.get("billingMonth"),
                    i.get("issuedDate"), i.get("dueDate"), i.get("totalAmount"),
                    i.get("paidAmount"), i.get("remainingAmount"), i.get("status")
                });
            }
        }, err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void loadPayments() {
        AsyncTask.run(this, portalController::getMyPayments, list -> {
            paymentModel.setRowCount(0);
            for (Map<String, Object> p : list) {
                paymentModel.addRow(new Object[]{
                    p.get("paymentCode"), p.get("invoiceId"), p.get("amount"), p.get("paymentMethod"),
                    p.get("transactionReference"), p.get("paymentDate"), p.get("status"), p.get("note")
                });
            }
        }, err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void loadNotifications() {
        AsyncTask.run(this, () -> notificationController.getNotifications(true), list -> {
            notiModel.setRowCount(0);
            for (Map<String, Object> n : list) {
                notiModel.addRow(new Object[]{
                    n.get("notificationId"), n.get("notificationType"), n.get("title"),
                    n.get("sentAt"), n.get("readAt")
                });
            }
        }, err -> DialogUtil.showError(this, err.getMessage()));
    }

    private void loadSelectedNotiContent(Long id) {
        if (id == null) {
            return;
        }
        AsyncTask.run(this, () -> notificationController.getNotifications(true), list -> {
            for (Map<String, Object> n : list) {
                if (String.valueOf(id).equals(String.valueOf(n.get("notificationId")))) {
                    txtNotiContent.setText("Tiêu đề: " + str(n.get("title")) + "\n\n" + str(n.get("content")));
                    return;
                }
            }
        }, err -> DialogUtil.showError(this, err.getMessage()));
    }

    // ==================== SIDEBAR & HEADER ====================

    private JPanel createSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setPreferredSize(new Dimension(230, 0));
        sidebar.setBackground(UITheme.SIDEBAR_BG);

        JPanel brandPanel = new JPanel(new GridLayout(2, 1, 0, 2));
        brandPanel.setBackground(UITheme.SIDEBAR_BG);
        brandPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JLabel lblBrand = new JLabel("NHÀ TRỌ");
        lblBrand.setFont(UITheme.FONT_SUBTITLE);
        lblBrand.setForeground(Color.WHITE);

        JLabel lblRole = new JLabel("Dành cho người thuê");
        lblRole.setFont(UITheme.FONT_BODY);
        lblRole.setForeground(new Color(148, 163, 184));

        brandPanel.add(lblBrand);
        brandPanel.add(lblRole);
        sidebar.add(brandPanel, BorderLayout.NORTH);

        JPanel menuPanel = new JPanel(new GridLayout(5, 1, 0, 4));
        menuPanel.setBackground(UITheme.SIDEBAR_BG);
        menuPanel.setBorder(BorderFactory.createEmptyBorder(4, 10, 10, 10));

        addMenuItem(menuPanel, "MY_ROOM", "Phòng và hồ sơ");
        addMenuItem(menuPanel, "MY_CONTRACTS", "Hợp đồng");
        addMenuItem(menuPanel, "MY_INVOICES", "Hóa đơn");
        addMenuItem(menuPanel, "MY_PAYMENTS", "Thanh toán");
        addMenuItem(menuPanel, "MY_NOTIFICATIONS", "Thông báo");

        JPanel menuWrapper = new JPanel(new BorderLayout());
        menuWrapper.setBackground(UITheme.SIDEBAR_BG);
        menuWrapper.add(menuPanel, BorderLayout.NORTH);
        sidebar.add(menuWrapper, BorderLayout.CENTER);

        JPanel footerPanel = new JPanel(new BorderLayout());
        footerPanel.setBackground(UITheme.SIDEBAR_BG);
        footerPanel.setBorder(BorderFactory.createEmptyBorder(12, 16, 16, 16));

        JButton btnLogout = UITheme.createDangerButton("Đăng xuất");
        btnLogout.addActionListener(e -> handleLogout());
        footerPanel.add(btnLogout, BorderLayout.CENTER);
        sidebar.add(footerPanel, BorderLayout.SOUTH);

        return sidebar;
    }

    private void addMenuItem(JPanel container, String key, String label) {
        JButton btn = new JButton(label);
        btn.setFont(UITheme.FONT_BOLD);
        btn.setForeground(new Color(226, 232, 240));
        btn.setBackground(UITheme.SIDEBAR_BG);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setOpaque(true);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!key.equals(activeKey)) {
                    btn.setBackground(UITheme.SIDEBAR_ACTIVE);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!key.equals(activeKey)) {
                    btn.setBackground(UITheme.SIDEBAR_BG);
                }
            }
        });

        btn.addActionListener(e -> switchSection(key, label));
        menuButtons.put(key, btn);
        container.add(btn);
    }

    private JPanel createHeaderBar() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(UITheme.BG_CARD);
        header.setPreferredSize(new Dimension(0, 56));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UITheme.BORDER),
                BorderFactory.createEmptyBorder(0, 20, 0, 20)
        ));

        lblPageTitle = UITheme.createTitleLabel("Phòng và hồ sơ của tôi");
        header.add(lblPageTitle, BorderLayout.WEST);

        JPanel userBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 16));
        userBox.setBackground(UITheme.BG_CARD);

        String username = SessionManager.getInstance().getUsername();
        JLabel lblUser = new JLabel("Người thuê: " + (username != null ? username : "Người thuê"));
        lblUser.setFont(UITheme.FONT_BOLD);
        lblUser.setForeground(UITheme.TEXT_MUTED);
        userBox.add(lblUser);

        header.add(userBox, BorderLayout.EAST);
        return header;
    }

    private void switchSection(String key, String title) {
        activeKey = key;
        lblPageTitle.setText(title);
        cardLayout.show(contentPanel, key);
        switch (key) {
            case "MY_ROOM":
                loadProfile();
                loadInvoices();
                break;
            case "MY_CONTRACTS": loadContracts(); break;
            case "MY_INVOICES": loadInvoices(); break;
            case "MY_PAYMENTS": loadPayments(); break;
            case "MY_NOTIFICATIONS": loadNotifications(); break;
        }

        for (Map.Entry<String, JButton> entry : menuButtons.entrySet()) {
            JButton btn = entry.getValue();
            if (entry.getKey().equals(key)) {
                btn.setBackground(UITheme.PRIMARY);
                btn.setForeground(Color.WHITE);
            } else {
                btn.setBackground(UITheme.SIDEBAR_BG);
                btn.setForeground(new Color(226, 232, 240));
            }
        }
    }

    private void handleLogout() {
        if (DialogUtil.confirm(this, "Bạn muốn đăng xuất?")) {
            setEnabled(false);
            AsyncTask.run(this, () -> {
                loginController.logout();
                return null;
            }, done -> {
                dispose();
                new LoginFrame(socketClient).setVisible(true);
            }, error -> setEnabled(true));
        }
    }

    private String str(Object val) {
        return val == null ? "-" : String.valueOf(val);
    }
}
