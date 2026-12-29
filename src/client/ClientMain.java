package client;

import javax.swing.SwingUtilities;

import client.config.ClientConfig;
import client.network.SocketClient;
import client.ui.common.UITheme;
import client.ui.login.LoginFrame;

public class ClientMain {
    public static void main(String[] args) {
        UITheme.setupLookAndFeel();

        ClientConfig config = ClientConfig.load();
        SocketClient socketClient = new SocketClient(config);

        SwingUtilities.invokeLater(() -> {
            LoginFrame loginFrame = new LoginFrame(socketClient);
            // Chạy LAN thì nhập IP máy Kiên. Chạy một máy giữ IP trong cấu hình.
            if (args.length > 0 && "--lan".equals(args[0])) {
                loginFrame.promptForServer();
            }
            loginFrame.setVisible(true);
        });
    }
}
