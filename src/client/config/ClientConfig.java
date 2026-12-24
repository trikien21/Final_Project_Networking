package client.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

public class ClientConfig {
    private static final String DEFAULT_CONFIG_PATH = "config/client.properties";
    private static final String DEFAULT_HOST = "127.0.0.1";
    private static final int DEFAULT_PORT = 5050;
    private static final int DEFAULT_CONNECT_TIMEOUT_MS = 5000;
    private static final int DEFAULT_READ_TIMEOUT_MS = 15000;

    private final String serverHost;
    private final int serverPort;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;

    private ClientConfig(String serverHost, int serverPort, int connectTimeoutMs, int readTimeoutMs) {
        this.serverHost = serverHost;
        this.serverPort = serverPort;
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
    }

    public static ClientConfig load() {
        return load(DEFAULT_CONFIG_PATH);
    }

    public static ClientConfig load(String filePath) {
        Properties props = new Properties();
        File configFile = new File(filePath);

        if (configFile.exists() && configFile.isFile()) {
            try (FileInputStream fis = new FileInputStream(configFile);
                    InputStreamReader reader = new InputStreamReader(fis, StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException e) {
                System.err.println("[ClientConfig] Khong doc duoc file cau hinh (" + filePath
                        + "), dung gia tri mac dinh. Loi: " + e.getMessage());
            }
        } else {
            System.err.println("[ClientConfig] Khong tim thay file " + filePath
                    + ", dung gia tri mac dinh (127.0.0.1:5050).");
        }

        String host = props.getProperty("server.host", DEFAULT_HOST).trim();
        if (host.isEmpty()) {
            host = DEFAULT_HOST;
        }

        int port = parseIntInRange(props.getProperty("server.port"), DEFAULT_PORT, 1, 65535);
        int connectTimeout = parseIntInRange(
                props.getProperty("socket.connect.timeout.ms"), DEFAULT_CONNECT_TIMEOUT_MS, 500, 60000);
        int readTimeout = parseIntInRange(
                props.getProperty("socket.read.timeout.ms"), DEFAULT_READ_TIMEOUT_MS, 1000, 120000);

        return new ClientConfig(host, port, connectTimeout, readTimeout);
    }

    private static int parseIntInRange(String value, int defaultValue, int min, int max) {
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed < min || parsed > max) {
                return defaultValue;
            }
            return parsed;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public String getServerHost() {
        return serverHost;
    }

    public int getServerPort() {
        return serverPort;
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    @Override
    public String toString() {
        return "ClientConfig{"
                + "serverHost='" + serverHost + '\''
                + ", serverPort=" + serverPort
                + ", connectTimeoutMs=" + connectTimeoutMs
                + ", readTimeoutMs=" + readTimeoutMs
                + '}';
    }
}
