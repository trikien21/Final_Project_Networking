package client.ui.login;

import java.awt.BorderLayout;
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
import client.ui.common.DialogUtil;
import client.ui.common.UITheme;
import client.ui.tenant.TenantDashboard;

public class LoginFrame extends JFrame {
    private final SocketClient socketClient;
    private final LoginController loginController;

    private JTextField txtHost;
    private JButton btnCheck;
    private JTextField txtUsername;
    private JPasswordField txtPassword;
    private JLabel lblError;
    private JButton btnLogin;

    public LoginFrame(SocketClient socketClient) {
        this.socketClient = socketClient;
        this.loginController = new LoginController(socketClient);
        initUI();
    }

    public void promptForServer() {
        txtHost.setText("");
        lblError.setText("Nhập IP Wi-Fi trên cửa sổ máy chủ.");
        lblError.setForeground(UITheme.TEXT_MUTED);
    }

    private void initUI() {
        setTitle("Quản lý nhà trọ - Đăng nhập");
        setSize(460, 610);
        setMinimumSize(new Dimension(440, 600));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new GridBagLayout());
        root.setBackground(UITheme.BG_LIGHT);
        root.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        // Card dang nhap o giua
        JPanel card = new JPanel(new BorderLayout(0, 16));
        card.setBackground(UITheme.BG_CARD);
        card.setPreferredSize(new Dimension(380, 505));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(28, 28, 24, 28)));

        // Header
        JPanel headerPanel = new JPanel(new GridLayout(2, 1, 0, 4));
        headerPanel.setBackground(UITheme.BG_CARD);

        JLabel lblBrand = UITheme.createTitleLabel("QUẢN LÝ NHÀ TRỌ");
        lblBrand.setHorizontalAlignment(SwingConstants.CENTER);

        JLabel lblSub = new JLabel("Đăng nhập để lưu và xem dữ liệu");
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
        formPanel.add(UITheme.createLabel("IP máy chủ"), gbc);

        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 14, 0);
        JPanel address = new JPanel(new BorderLayout(8, 0));
        address.setOpaque(false);
        txtHost = UITheme.createTextField(12);
        txtHost.setText(socketClient.getServerHost());
        txtHost.setToolTipText("Ví dụ 192.168.1.10. Chạy một máy dùng 127.0.0.1");
        btnCheck = UITheme.createSecondaryButton("Kiểm tra");
        btnCheck.addActionListener(e -> checkConnection());
        address.add(txtHost, BorderLayout.CENTER);
        address.add(btnCheck, BorderLayout.EAST);
        formPanel.add(address, gbc);

        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 6, 0);
        formPanel.add(UITheme.createLabel("Tên đăng nhập"), gbc);

        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 14, 0);
        txtUsername = UITheme.createTextField(20);
        formPanel.add(txtUsername, gbc);

        gbc.gridy = 4;
        gbc.insets = new Insets(0, 0, 6, 0);
        formPanel.add(UITheme.createLabel("Mật khẩu"), gbc);

        gbc.gridy = 5;
        gbc.insets = new Insets(0, 0, 10, 0);
        txtPassword = UITheme.createPasswordField(20);
        formPanel.add(txtPassword, gbc);

        gbc.gridy = 6;
        gbc.insets = new Insets(0, 0, 12, 0);
        lblError = new JLabel(" ");
        lblError.setFont(UITheme.FONT_BODY);
        lblError.setForeground(UITheme.DANGER);
        formPanel.add(lblError, gbc);

        gbc.gridy = 7;
        gbc.insets = new Insets(0, 0, 0, 0);
        btnLogin = UITheme.createPrimaryButton("Đăng nhập");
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

        JButton btnDemoAdmin = UITheme.createSecondaryButton("Thử quản trị");
        btnDemoAdmin.addActionListener(e -> openDemo("ADMIN"));

        JButton btnDemoTenant = UITheme.createSecondaryButton("Thử người thuê");
        btnDemoTenant.addActionListener(e -> openDemo("TENANT"));

        demoPanel.add(btnDemoAdmin);
        demoPanel.add(btnDemoTenant);
        JPanel preview = new JPanel(new BorderLayout());
        preview.setBackground(UITheme.BG_CARD);
        JLabel previewTitle = UITheme.createLabel("Xem thử ngoại tuyến (không lưu)");
        previewTitle.setHorizontalAlignment(SwingConstants.CENTER);
        preview.add(previewTitle, BorderLayout.NORTH);
        preview.add(demoPanel, BorderLayout.CENTER);
        card.add(preview, BorderLayout.SOUTH);

        root.add(card);
        setContentPane(root);

        // Cho phep bam Enter de dang nhap nhanh
        getRootPane().setDefaultButton(btnLogin);
    }

    private boolean validateAddress(String host) {
        lblError.setForeground(UITheme.DANGER);
        lblError.setText(" ");
        if (loginController.validAddress(host)) return true;
        lblError.setText("Nhập IP hợp lệ, ví dụ 192.168.1.10.");
        txtHost.requestFocusInWindow();
        return false;
    }

    private void setBusy(boolean busy) {
        txtHost.setEnabled(!busy);
        btnCheck.setEnabled(!busy);
        btnLogin.setEnabled(!busy);
    }

    private void checkConnection() {
        String host = txtHost.getText().trim();
        if (!validateAddress(host)) return;
        setBusy(true);
        AsyncTask.run(this, () -> {
            loginController.checkConnection(host);
            return null;
        }, done -> {
            setBusy(false);
            DialogUtil.showInfo(this, "Máy chủ " + host + " đã phản hồi. Bạn có thể đăng nhập.");
            txtUsername.requestFocusInWindow();
        }, error -> {
            setBusy(false);
            DialogUtil.showError(this, error.getMessage());
        });
    }

    private void handleLogin() {
        String host = txtHost.getText().trim();
        if (!validateAddress(host)) return;
        String username = txtUsername.getText();
        String password = new String(txtPassword.getPassword());

        String validationError = loginController.validate(username, password);
        if (validationError != null) {
            lblError.setText(validationError);
            return;
        }

        lblError.setText(" ");
        setBusy(true);
        btnLogin.setText("Đang đăng nhập...");

        AsyncTask.run(
                this,
                () -> {
                    socketClient.setServerHost(host);
                    return loginController.login(username, password);
                },
                this::openDashboardByRole,
                error -> {
                    setBusy(false);
                    btnLogin.setText("Đăng nhập");
                    DialogUtil.showError(this, error.getMessage());
                });
    }

    private void openDemo(String role) {
        if (!btnLogin.isEnabled()) return;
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
