package client.network;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

import client.config.ClientConfig;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;


public class SocketClient {
    private final ClientConfig config;
    private final ObjectMapper mapper;

    private Socket socket;
    private BufferedReader in;
    private BufferedWriter out;

    public SocketClient(ClientConfig config) {
        this.config = config;
        this.mapper = createObjectMapper();
    }

    private ObjectMapper createObjectMapper() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return objectMapper;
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
        } catch(SocketTimeoutException e) {
            close();
            throw new IOException("Het thoi gian cho ket noi den Server (" + config.getServerHost() 
                    + ":" + config.getServerPort() + ")", e);
        } catch (IOException e) {
            close();
            throw new IOException("Khong the ket noi den Server (" + config.getServerHost()
                    + ":" + config.getServerPort() + "):" + e.getMessage(), e);        }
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

    public synchronized String sendJson(String jsonRequest) throws IOException{
        if (!isConnected()) {
            connect();
        }

        try {
            out.write(jsonRequest);
            out.write("\n");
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
        } catch(IOException e) {
            close();
            throw new IOException("Loi truyen nhan du lieu voi Server: " + e.getMessage(), e);
        }
    }

    public synchronized Map<String, Object> sendRequest(String action, String token, Object data) throws IOException {
        Map<String, Object> requestMap = new LinkedHashMap<>();
        requestMap.put("action", action);
        if (token != null && !token.isEmpty()) {
            requestMap.put("token", token);
        }
        requestMap.put("data", data);
        String requestJson = mapper.writeValueAsString(requestMap);
        String responseJson = sendJson(requestJson);
        return mapper.readValue(responseJson, new TypeReference<Map<String, Object>>() {});
    }
}
