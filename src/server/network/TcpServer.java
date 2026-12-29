package server.network;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import server.config.ServerConfig;

public class TcpServer {
    private final ServerConfig config;
    private final RequestDispatcher dispatcher;
    private final ExecutorService executorService;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private ServerSocket serverSocket;

    public TcpServer(ServerConfig config, RequestDispatcher dispatcher) {
        this.config = config;
        this.dispatcher = dispatcher;
        this.executorService = Executors.newFixedThreadPool(config.getThreadPoolSize());
    }

    public void start() throws IOException {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        InetAddress bindAddress = InetAddress.getByName(config.getHost());
        serverSocket = new ServerSocket(config.getPort(), 5050, bindAddress);
        System.out.println("[Server] TCP Server dang lang nghe tai "
                + config.getHost() + ":" + config.getPort()
                + " (Thread pool: " + config.getThreadPoolSize() + ")");

        while (running.get()) {
            try {
                Socket clientSocket = serverSocket.accept();
                // Giao kết nối cho một luồng trong nhóm để Server tiếp tục nhận máy khác.
                executorService.submit(new ClientHandler(clientSocket, dispatcher));
            } catch (SocketException e) {
                if (running.get()) {
                    System.err.println("[Server] Loi ket noi Socket: " + e.getMessage());
                }
            }
        }
    }

    public void stop() {
        if (!running.compareAndSet(true, false)) {
            return;
        }
        System.out.println("[Server] Dang dung TCP Server...");
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
        System.out.println("[Server] Da dung TCP Server.");
    }
}
