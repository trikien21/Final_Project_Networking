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
import java.util.List;
import client.Vietnamese;

import client.config.ClientConfig;
import com.fasterxml.jackson.core.type.TypeReference;
import common.dto.Request;
import common.dto.Response;
import common.protocol.JsonUtil;
import common.protocol.ProtocolConstants;

public class SocketClient {
    private final ClientConfig config;
    private volatile String serverHost;

    private Socket socket;
    private BufferedReader in;
    private BufferedWriter out;

    public SocketClient(ClientConfig config) {
        this.config = config;
        this.serverHost = config.getServerHost();
    }

    public String getServerHost() {
        return serverHost;
    }

    // Đổi máy chủ trước khi đăng nhập, không ghi đè client.properties.
    public synchronized void setServerHost(String host) {
        if (!serverHost.equals(host)) {
            close();
            serverHost = host;
        }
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
                    new InetSocketAddress(serverHost, config.getServerPort()),
                    config.getConnectTimeoutMs());
            socket.setSoTimeout(config.getReadTimeoutMs());

            out = new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        } catch (UnknownHostException e) {
            close();
            throw new IOException("Không tìm thấy địa chỉ máy chủ: " + serverHost, e);
        } catch (SocketTimeoutException e) {
            close();
            throw new IOException("Hết thời gian chờ kết nối đến máy chủ (" + serverHost
                    + ":" + config.getServerPort() + ")", e);
        } catch (IOException e) {
            close();
            throw new IOException("Không thể kết nối đến " + serverHost + ":" + config.getServerPort()
                    + ".\nKiểm tra IP, Wi-Fi và cửa sổ máy chủ.", e);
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

    // Mỗi lần gửi một dòng JSON và đọc đúng một dòng trả lời.
    // Dùng synchronized để hai màn hình không đọc nhầm phản hồi của nhau.
    private synchronized String sendJson(String jsonRequest) throws IOException {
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
                throw new IOException("Máy chủ đã đóng kết nối.");
            }
            return responseLine;
        } catch (SocketTimeoutException e) {
            close();
            throw new IOException("Máy chủ phản hồi quá chậm. Vui lòng thử lại.", e);
        } catch (IOException e) {
            close();
            throw new IOException("Mất kết nối với máy chủ. Vui lòng kết nối lại.", e);
        }
    }

    public Response send(Request request) throws IOException {
        String requestJson = JsonUtil.toJson(request);
        String responseJson = sendJson(requestJson);
        return JsonUtil.fromJson(responseJson, Response.class);
    }

    public Map<String, Object> sendRequest(String action, String token, Object data) throws IOException {
        String cleanToken = (token != null && !token.isEmpty()) ? token : null;
        Request request = new Request(action, cleanToken, data);
        String requestJson = JsonUtil.toJson(request);
        String responseJson = sendJson(requestJson);
        return JsonUtil.getMapper().readValue(responseJson, new TypeReference<Map<String, Object>>() {});
    }

    // Các yêu cầu sau khi đăng nhập dùng chung phiên hiện tại.
    public Object request(String action, Object data) throws IOException {
        String token = SessionManager.getInstance().getToken();
        Map<String, Object> response = sendRequest(action, token, data);
        Vietnamese.checkSuccess(response);
        return response.get("data");
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> requestList(String action, Object data) throws IOException {
        Object result = request(action, data);
        if (result instanceof List) return (List<Map<String, Object>>) result;
        throw new IOException("Máy chủ không trả về danh sách.");
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> requestMap(String action, Object data) throws IOException {
        Object result = request(action, data);
        if (result instanceof Map) return (Map<String, Object>) result;
        throw new IOException("Dữ liệu máy chủ trả về không đúng định dạng.");
    }
}
