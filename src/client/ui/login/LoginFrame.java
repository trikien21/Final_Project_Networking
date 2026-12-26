package client.ui.login;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

import client.controller.LoginController;
import client.network.SessionManager;
import client.network.SocketClient;
import client.ui.admin.AdminDashboard;
import client.ui.common.AsyncTask;
import client.ui.common.UITheme;
import client.ui.tenant.TenantDashboard;

public class LoginFrame extends JFrame {
    private final SocketClient socketClient;
    private final LoginController loginController;

    private JTextField txtUsername;
    private JPasswordField txtPassword;
    private JLabel lblError;
    private JButton btnLogin;

    public LoginFrame(SocketClient socketClient) {
        this.socketClient = socketClient;
        this.loginController = new LoginController(socketClient);
        initUI();
    }

    private void initUI() {
        setTitle("Rental Management System - Dang nhap");
        setSize(440, 470);
        setMinimumSize(new Dimension(420, 450));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new GridBagLayout());
        root.setBackground(UITheme.BG_LIGHT);
        root.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        // Card dang nhap o giua
        JPanel card = new JPanel(new BorderLayout(0, 16));
        card.setBackground(UITheme.BG_CARD);
        card.setPreferredSize(new Dimension(360, 385));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(28, 28, 24, 28)));

        // Header
        JPanel headerPanel = new JPanel(new GridLayout(2, 1, 0, 4));
        headerPanel.setBackground(UITheme.BG_CARD);

        JLabel lblBrand = UITheme.createTitleLabel("RENTAL MANAGEMENT");
        lblBrand.setHorizontalAlignment(SwingConstants.CENTER);

        JLabel lblSub = new JLabel("He thong quan ly nha tro - Dang nhap");
        lblSub.setFont(UITheme.FONT_BODY);
        lblSub.setForeground(UITheme.TEXT_MUTED);
        lblSub.setHorizontalAlignment(SwingConstants.CENTER);

        headerPanel.add(lblBrand);
        headerPanel.add(lblSub);
        card.add(headerPanel, BorderLayout.NORTH);

        // Form nhap lieu
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBackground(UITheme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 6, 0);
        formPanel.add(UITheme.createLabel("Ten dang nhap"), gbc);

        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 14, 0);
        txtUsername = UITheme.createTextField(20);
        formPanel.add(txtUsername, gbc);

        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 6, 0);
        formPanel.add(UITheme.createLabel("Mat khau"), gbc);

        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 10, 0);
        txtPassword = UITheme.createPasswordField(20);
        formPanel.add(txtPassword, gbc);

        gbc.gridy = 4;
        gbc.insets = new Insets(0, 0, 12, 0);
        lblError = new JLabel(" ");
        lblError.setFont(UITheme.FONT_BODY);
        lblError.setForeground(UITheme.DANGER);
        formPanel.add(lblError, gbc);

        gbc.gridy = 5;
        gbc.insets = new Insets(0, 0, 0, 0);
        btnLogin = UITheme.createPrimaryButton("Dang nhap");
        btnLogin.setPreferredSize(new Dimension(0, 40));
        btnLogin.addActionListener(e -> handleLogin());
        formPanel.add(btnLogin, gbc);

        card.add(formPanel, BorderLayout.CENTER);

        // Thanh demo offline (de xem truoc UI khi Server chua bat)
        JPanel demoPanel = new JPanel(new GridLayout(1, 2, 10, 0));
        demoPanel.setBackground(UITheme.BG_CARD);
        demoPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UITheme.BORDER),
                BorderFactory.createEmptyBorder(12, 0, 0, 0)));

        JButton btnDemoAdmin = UITheme.createSecondaryButton("Demo Admin");
        btnDemoAdmin.addActionListener(e -> openDemo("ADMIN"));

        JButton btnDemoTenant = UITheme.createSecondaryButton("Demo Nguoi thue");
        btnDemoTenant.addActionListener(e -> openDemo("TENANT"));

        demoPanel.add(btnDemoAdmin);
        demoPanel.add(btnDemoTenant);
        card.add(demoPanel, BorderLayout.SOUTH);

        root.add(card);
        setContentPane(root);

        // Cho phep bam Enter de dang nhap nhanh
        getRootPane().setDefaultButton(btnLogin);
    }

    private void handleLogin() {
        String username = txtUsername.getText();
        String password = new String(txtPassword.getPassword());

        String validationError = loginController.validate(username, password);
        if (validationError != null) {
            lblError.setText(validationError);
            return;
        }

        lblError.setText(" ");
        btnLogin.setEnabled(false);
        btnLogin.setText("Dang dang nhap...");

        AsyncTask.run(
                this,
                () -> loginController.login(username, password),
                role -> {
                    btnLogin.setEnabled(true);
                    btnLogin.setText("Dang nhap");
                    openDashboardByRole(role);
                },
                error -> {
                    btnLogin.setEnabled(true);
                    btnLogin.setText("Dang nhap");
                    lblError.setText(error.getMessage());
                });
    }

    private void openDemo(String role) {
        if ("ADMIN".equals(role)) {
            SessionManager.getInstance().setSession("DEMO_TOKEN", 1L, "admin_demo", "ADMIN", null);
        } else {
            SessionManager.getInstance().setSession("DEMO_TOKEN", 2L, "tenant_demo", "TENANT", 101L);
        }
        openDashboardByRole(role);
    }

    private void openDashboardByRole(String role) {
        dispose();
        if ("ADMIN".equalsIgnoreCase(role)) {
            new AdminDashboard(socketClient).setVisible(true);
        } else {
            new TenantDashboard(socketClient).setVisible(true);
        }
    }
}