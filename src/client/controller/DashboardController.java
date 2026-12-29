package client.controller;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import client.network.SocketClient;

public class DashboardController {
    private final SocketClient socketClient;

    public DashboardController(SocketClient socketClient) {
        this.socketClient = socketClient;
    }

    public Map<String, Object> getSummary() throws IOException {
        return socketClient.requestMap("GET_DASHBOARD_SUMMARY", null);
    }

    public List<Map<String, Object>> getOverdueInvoices() throws IOException {
        return socketClient.requestList("GET_OVERDUE_INVOICES", null);
    }
}
