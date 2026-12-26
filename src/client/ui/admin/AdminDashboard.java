package client.ui.admin;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import client.controller.LoginController;
import client.network.SessionManager;
import client.network.SocketClient;
import client.ui.common.DialogUtil;
import client.ui.common.UITheme;
import client.ui.login.LoginFrame;

public class AdminDashboard extends JFrame {
    private final SocketClient socketClient;
    private final LoginController loginController;

    private CardLayout cardLayout;
    private JPanel contentPanel;
    private JLabel lblPageTitle;
    private final Map<String, JButton> menuButtons = new LinkedHashMap<>();
    private String activeKey = "DASHBOARD";

    public AdminDashboard(SocketClient socketClient) {
        this.socketClient = socketClient;
        this.loginController = new LoginController(socketClient);
        initUI();
    }

    private void initUI() {
        setTitle("Rental Management System - Quan tri vien");
        setSize(1200, 740);
        setMinimumSize(new Dimension(1024, 640));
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

        // Dang ky cac man hinh (se thay bang Panel that o Chang 4 - 7)
        contentPanel.add(createPlaceholder("Tong quan & Thong ke (F08)"), "DASHBOARD");
        contentPanel.add(createPlaceholder("Quan ly Phong tro (F02)"), "ROOMS");
        contentPanel.add(createPlaceholder("Quan ly Nguoi thue (F03)"), "TENANTS");
        contentPanel.add(createPlaceholder("Quan ly Hop dong (F04)"), "CONTRACTS");
        contentPanel.add(createPlaceholder("Quan ly Dien nuoc (Utility)"), "UTILITIES");
        contentPanel.add(createPlaceholder("Quan ly Hoa don (F05)"), "INVOICES");
        contentPanel.add(createPlaceholder("Quan ly Thanh toan (F06)"), "PAYMENTS");
        contentPanel.add(createPlaceholder("Quan ly Tai khoan (F07)"), "USERS");
        contentPanel.add(createPlaceholder("Thong bao & Nhac han"), "NOTIFICATIONS");

        mainArea.add(contentPanel, BorderLayout.CENTER);
        add(mainArea, BorderLayout.CENTER);

        switchSection("DASHBOARD", "Tong quan & Thong ke");
    }

    private JPanel createSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setPreferredSize(new Dimension(230, 0));
        sidebar.setBackground(UITheme.SIDEBAR_BG);

        // Brand
        JPanel brandPanel = new JPanel(new GridLayout(2, 1, 0, 2));
        brandPanel.setBackground(UITheme.SIDEBAR_BG);
        brandPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JLabel lblBrand = new JLabel("RENTAL SYSTEM");
        lblBrand.setFont(UITheme.FONT_SUBTITLE);
        lblBrand.setForeground(Color.WHITE);

        JLabel lblRole = new JLabel("Bang dieu khien Admin");
        lblRole.setFont(UITheme.FONT_BODY);
        lblRole.setForeground(new Color(148, 163, 184));

        brandPanel.add(lblBrand);
        brandPanel.add(lblRole);
        sidebar.add(brandPanel, BorderLayout.NORTH);

        // Danh sach menu
        JPanel menuPanel = new JPanel(new GridLayout(9, 1, 0, 4));
        menuPanel.setBackground(UITheme.SIDEBAR_BG);
        menuPanel.setBorder(BorderFactory.createEmptyBorder(4, 10, 10, 10));

        addMenuItem(menuPanel, "DASHBOARD", "Tong quan");
        addMenuItem(menuPanel, "ROOMS", "Phong tro");
        addMenuItem(menuPanel, "TENANTS", "Nguoi thue");
        addMenuItem(menuPanel, "CONTRACTS", "Hop dong");
        addMenuItem(menuPanel, "UTILITIES", "Dien nuoc");
        addMenuItem(menuPanel, "INVOICES", "Hoa don");
        addMenuItem(menuPanel, "PAYMENTS", "Thanh toan");
        addMenuItem(menuPanel, "USERS", "Tai khoan");
        addMenuItem(menuPanel, "NOTIFICATIONS", "Thong bao");

        JPanel menuWrapper = new JPanel(new BorderLayout());
        menuWrapper.setBackground(UITheme.SIDEBAR_BG);
        menuWrapper.add(menuPanel, BorderLayout.NORTH);
        sidebar.add(menuWrapper, BorderLayout.CENTER);

        // Nut Dang xuat o duoi cung
        JPanel footerPanel = new JPanel(new BorderLayout());
        footerPanel.setBackground(UITheme.SIDEBAR_BG);
        footerPanel.setBorder(BorderFactory.createEmptyBorder(12, 16, 16, 16));

        JButton btnLogout = UITheme.createDangerButton("Dang xuat");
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
                BorderFactory.createEmptyBorder(0, 20, 0, 20)));

        lblPageTitle = UITheme.createTitleLabel("Tong quan");
        header.add(lblPageTitle, BorderLayout.WEST);

        JPanel userBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 16));
        userBox.setBackground(UITheme.BG_CARD);

        String username = SessionManager.getInstance().getUsername();
        JLabel lblUser = new JLabel("Tai khoan: " + (username != null ? username : "Admin") + " (ADMIN)");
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

    private JPanel createPlaceholder(String text) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(UITheme.BG_CARD);
        panel.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));

        JLabel label = new JLabel(text + " - Dang cho xay dung o chang tiep theo");
        label.setFont(UITheme.FONT_SUBTITLE);
        label.setForeground(UITheme.TEXT_MUTED);
        panel.add(label);
        return panel;
    }

    private void handleLogout() {
        if (DialogUtil.confirm(this, "Ban co chac chan muon dang xuat khong?")) {
            loginController.logout();
            dispose();
            new LoginFrame(socketClient).setVisible(true);
        }
    }
}