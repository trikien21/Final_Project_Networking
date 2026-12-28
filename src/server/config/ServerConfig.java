package server.config;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import common.protocol.ProtocolConstants;

public class ServerConfig {
    public static final String DEFAULT_CONFIG_PATH = "config/server.properties";

    private final String host;
    private final int port;
    private final int threadPoolSize;
    private final String dbUrl;
    private final String dbUsername;
    private final String dbPassword;
    private final int sessionTimeoutMinutes;

    public ServerConfig(Properties props) {
        this.host = System.getProperty("server.host", props.getProperty("server.host", "0.0.0.0")).trim();
        this.port = parseInt(props.getProperty("server.port"), ProtocolConstants.DEFAULT_PORT);
        this.threadPoolSize = Math.max(4, parseInt(props.getProperty("server.thread.pool.size"), 20));
        this.dbUrl = props.getProperty(
                "db.url",
                "jdbc:mysql://127.0.0.1:3306/rental_management?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8")
                .trim();
        this.dbUsername = props.getProperty("db.username", "root").trim();
        this.dbPassword = props.getProperty("db.password", "root@123");
        this.sessionTimeoutMinutes = Math.max(1, parseInt(props.getProperty("session.timeout.minutes"), 120));
    }

    public static ServerConfig loadDefault() {
        return load(DEFAULT_CONFIG_PATH);
    }

    public static ServerConfig load(String filePath) {
        Properties props = new Properties();
        try (InputStream in = new FileInputStream(filePath)) {
            props.load(in);
        } catch (IOException e) {
            System.err.println("[ServerConfig] Khong doc duoc file " + filePath
                    + ", su dung gia tri mac dinh. Chi tiet: " + e.getMessage());
        }
        return new ServerConfig(props);
    }

    private static int parseInt(String raw, int defaultValue) {
        if (raw == null || raw.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public int getThreadPoolSize() {
        return threadPoolSize;
    }

    public String getDbUrl() {
        return dbUrl;
    }

    public String getDbUsername() {
        return dbUsername;
    }

    public String getDbPassword() {
        return dbPassword;
    }

    public int getSessionTimeoutMinutes() {
        return sessionTimeoutMinutes;
    }
}
