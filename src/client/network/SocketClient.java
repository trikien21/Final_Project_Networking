package client.network;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import client.config.ClientConfig;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import common.dto.Request;
import common.dto.Response;
import common.protocol.JsonUtil;
import common.protocol.ProtocolConstants;

public class SocketClient {
    private final ClientConfig config;
    private final ObjectMapper mapper;

    private Socket socket;
    private BufferedReader in;
    private BufferedWriter out;

    public SocketClient(ClientConfig config) {
        this.config = config;
        this.mapper = JsonUtil.getMapper();
    }

    public ObjectMapper getMapper() {
        return mapper;
    }

    public synchronized boolean isConnected() {
        return socket != null && socket.isConnected() && !socket.isClosed();
    }

    public synchronized void connect() throws IOException {
        if (isConnected()) {
            return;
        }
        close();

        try {
            socket = new Socket();
            socket.connect(
                    new InetSocketAddress(config.getServerHost(), config.getServerPort()),
                    config.getConnectTimeoutMs()
            );
            socket.setSoTimeout(config.getReadTimeoutMs());

            out = new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
            );
            in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)
            );
        } catch (UnknownHostException e) {
            close();
            throw new IOException("Kh the tim thay dia chi Server: " + config.getServerHost(), e);
        } catch (SocketTimeoutException e) {
            close();
            throw new IOException("Het thoi gian cho ket noi den Server (" + config.getServerHost()
                    + ":" + config.getServerPort() + ")", e);
        } catch (IOException e) {
            close();
            throw new IOException("Khong the ket noi den Server (" + config.getServerHost()
                    + ":" + config.getServerPort() + "):" + e.getMessage(), e);
        }
    }

    public synchronized void close() {
        try {
            if (in != null) {
                in.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (out != null) {
                out.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
        in = null;
        out = null;
        socket = null;
    }

    public synchronized String sendJson(String jsonRequest) throws IOException {
        if (!isConnected()) {
            connect();
        }

        try {
            out.write(jsonRequest);
            out.write(ProtocolConstants.LINE_DELIMITER);
            out.flush();

            String responseLine = in.readLine();
            if (responseLine == null) {
                close();
                throw new IOException("Server da dong ket noi.");
            }
            return responseLine;
        } catch (SocketTimeoutException e) {
            close();
            throw new IOException("Server phan hoi qua thoi gian quy dinh.", e);
        } catch (IOException e) {
            close();
            throw new IOException("Loi truyen nhan du lieu voi Server: " + e.getMessage(), e);
        }
    }

    /**
     * Gui Request chuan cua common.dto va nhan Response chuan.
     */
    public synchronized Response send(Request request) throws IOException {
        String requestJson = JsonUtil.toJson(request);
        String responseJson = sendJson(requestJson);
        return JsonUtil.fromJson(responseJson, Response.class);
    }

    /**
     * Giu tuong thich nguoc cho cac Controller dang dung Map<String, Object>.
     */
    public synchronized Map<String, Object> sendRequest(String action, String token, Object data) throws IOException {
        String cleanToken = (token != null && !token.isEmpty()) ? token : null;
        Request request = new Request(action, cleanToken, data);
        String requestJson = JsonUtil.toJson(request);
        String responseJson = sendJson(requestJson);
        return mapper.readValue(responseJson, new TypeReference<Map<String, Object>>() {});
    }
}
