package client;

import java.io.IOException;
import java.util.Map;

import client.config.ClientConfig;
import client.network.SocketClient;

public class ClientMain {
    public static void main(String[] args) {
        System.out.println("Khoi dong Client");

        ClientConfig config = ClientConfig.load();
        System.out.println("Cau hinh da nap: " + config);

        SocketClient socketClient = new SocketClient(config);

        try {
            Map<String, Object> response = socketClient.sendRequest("PING", null, null);
            System.out.println("Phan hoi tu Server: " + response);
        } catch (IOException e) {
            System.out.println("Kiem tra bat loi mang thanh cong: " + e.getMessage());
        } finally {
            socketClient.close();
        }
    }
}