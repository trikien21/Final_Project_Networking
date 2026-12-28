package server;

import java.io.IOException;

import server.config.ServerConfig;
import server.dao.ContractDao;
import server.dao.DashboardDao;
import server.dao.InvoiceDao;
import server.dao.InvoiceDetailDao;
import server.dao.NotificationDao;
import server.dao.PaymentDao;
import server.dao.RoomDao;
import server.dao.TenantDao;
import server.dao.UserDao;
import server.dao.UtilityMeterDao;
import server.dao.UtilityRateDao;
import server.dao.UtilityReadingDao;
import server.db.DatabaseConnection;
import server.network.RequestDispatcher;
import server.network.TcpServer;
import server.security.TokenManager;
import server.service.AuthService;
import server.service.ContractService;
import server.service.DashboardService;
import server.service.InvoiceService;
import server.service.NotificationService;
import server.service.PaymentService;
import server.service.RoomService;
import server.service.TenantPortalService;
import server.service.TenantService;
import server.service.UserService;
import server.service.UtilityService;

public class ServerMain {
    public static void main(String[] args) {
        String configPath = args.length > 0 ? args[0] : ServerConfig.DEFAULT_CONFIG_PATH;
        ServerConfig config = ServerConfig.load(configPath);

        System.out.println("==================================================");
        System.out.println("  Rental Management System - TCP/JSON Server");
        System.out.println("==================================================");

        DatabaseConnection db = new DatabaseConnection(config);
        try {
            db.testConnection();
            System.out.println("[DB] Ket noi MySQL thanh cong: " + config.getDbUrl());
        } catch (IllegalStateException e) {
            System.err.println("[DB] " + e.getMessage());
            System.exit(1);
            return;
        }

        // DAOs
        UserDao userDao = new UserDao();
        RoomDao roomDao = new RoomDao();
        TenantDao tenantDao = new TenantDao();
        ContractDao contractDao = new ContractDao();
        UtilityRateDao utilityRateDao = new UtilityRateDao();
        UtilityMeterDao utilityMeterDao = new UtilityMeterDao();
        UtilityReadingDao utilityReadingDao = new UtilityReadingDao();
        InvoiceDao invoiceDao = new InvoiceDao();
        InvoiceDetailDao invoiceDetailDao = new InvoiceDetailDao();
        PaymentDao paymentDao = new PaymentDao();
        NotificationDao notificationDao = new NotificationDao();
        DashboardDao dashboardDao = new DashboardDao();

        // Security
        TokenManager tokenManager = new TokenManager(config.getSessionTimeoutMinutes());

        // Services
        AuthService authService = new AuthService(db, userDao, tokenManager);
        RoomService roomService = new RoomService(db, roomDao);
        TenantService tenantService = new TenantService(db, tenantDao);
        ContractService contractService = new ContractService(db, contractDao, roomDao, tenantDao);
        UtilityService utilityService = new UtilityService(
                db, utilityRateDao, utilityMeterDao, utilityReadingDao, roomDao, contractDao);
        InvoiceService invoiceService = new InvoiceService(
                db, invoiceDao, invoiceDetailDao, contractDao, notificationDao);
        PaymentService paymentService = new PaymentService(
                db, paymentDao, invoiceDao, notificationDao);
        UserService userService = new UserService(db, userDao, tenantDao, tokenManager);
        DashboardService dashboardService = new DashboardService(db, dashboardDao);
        NotificationService notificationService = new NotificationService(
                db, notificationDao, userDao, invoiceDao);
        TenantPortalService tenantPortalService = new TenantPortalService(
                db, contractDao, invoiceDao, paymentDao);

        // Network
        RequestDispatcher dispatcher = new RequestDispatcher(
                tokenManager,
                authService,
                roomService,
                tenantService,
                contractService,
                utilityService,
                invoiceService,
                paymentService,
                userService,
                dashboardService,
                notificationService,
                tenantPortalService
        );
        TcpServer tcpServer = new TcpServer(config, dispatcher);

        Runtime.getRuntime().addShutdownHook(new Thread(tcpServer::stop, "server-shutdown"));

        try {
            tcpServer.start();
        } catch (IOException e) {
            System.err.println("[Server] Khong the khoi dong TCP Server: " + e.getMessage());
            System.exit(1);
        }
    }
}
