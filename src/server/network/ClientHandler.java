package server.network;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import com.fasterxml.jackson.core.JsonProcessingException;
import common.dto.Request;
import common.dto.Response;
import common.protocol.JsonUtil;
import common.protocol.ProtocolConstants;
import server.exception.ServerException;

public class ClientHandler implements Runnable {
    private final Socket socket;
    private final RequestDispatcher dispatcher;

    public ClientHandler(Socket socket, RequestDispatcher dispatcher) {
        this.socket = socket;
        this.dispatcher = dispatcher;
    }

    @Override
    public void run() {
        String clientAddress = socket.getRemoteSocketAddress() != null
                ? socket.getRemoteSocketAddress().toString()
                : "unknown";
        System.out.println("[TCP] Client connected: " + clientAddress);

        try (Socket s = socket;
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(
                     new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))) {

            String line;
            // Một dòng là một yêu cầu JSON. Một kết nối có thể gửi nhiều yêu cầu.
            while ((line = in.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                Response response = processLine(line);
                String jsonResponse = JsonUtil.toJson(response);
                out.write(jsonResponse);
                out.write(ProtocolConstants.LINE_DELIMITER);
                out.flush();
            }
        } catch (IOException e) {
            System.out.println("[TCP] Client disconnected (" + clientAddress + "): " + e.getMessage());
        } finally {
            System.out.println("[TCP] Session closed: " + clientAddress);
        }
    }

    private Response processLine(String line) {
        try {
            Request request = JsonUtil.fromJson(line, Request.class);
            return dispatcher.dispatch(request);
        } catch (JsonProcessingException e) {
            return Response.error(ProtocolConstants.CODE_BAD_REQUEST,
                    "Dinh dang JSON khong hop le: " + e.getOriginalMessage());
        } catch (ServerException e) {
            return Response.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            System.err.println("[Server] Loi xu ly request: " + e.getMessage());
            e.printStackTrace(System.err);
            return Response.error(ProtocolConstants.CODE_INTERNAL_ERROR,
                    "Loi noi bo tren Server. Vui long thu lai sau.");
        }
    }
}
