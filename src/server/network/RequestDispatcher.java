package server.network;

import common.dto.Request;
import common.dto.Response;
import common.enums.UserRole;
import common.protocol.ProtocolConstants;
import server.exception.ServerException;
import server.security.SessionInfo;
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

public class RequestDispatcher {
    private final TokenManager tokenManager;
    private final AuthService authService;
    private final RoomService roomService;
    private final TenantService tenantService;
    private final ContractService contractService;
    private final UtilityService utilityService;
    private final InvoiceService invoiceService;
    private final PaymentService paymentService;
    private final UserService userService;
    private final DashboardService dashboardService;
    private final NotificationService notificationService;
    private final TenantPortalService tenantPortalService;

    public RequestDispatcher(
            TokenManager tokenManager,
            AuthService authService,
            RoomService roomService,
            TenantService tenantService,
            ContractService contractService,
            UtilityService utilityService,
            InvoiceService invoiceService,
            PaymentService paymentService,
            UserService userService,
            DashboardService dashboardService,
            NotificationService notificationService,
            TenantPortalService tenantPortalService) {
        this.tokenManager = tokenManager;
        this.authService = authService;
        this.roomService = roomService;
        this.tenantService = tenantService;
        this.contractService = contractService;
        this.utilityService = utilityService;
        this.invoiceService = invoiceService;
        this.paymentService = paymentService;
        this.userService = userService;
        this.dashboardService = dashboardService;
        this.notificationService = notificationService;
        this.tenantPortalService = tenantPortalService;
    }

    public Response dispatch(Request request) {
        if (request == null || request.getAction() == null || request.getAction().trim().isEmpty()) {
            return Response.error(ProtocolConstants.CODE_BAD_REQUEST, "Thieu truong 'action' trong yeu cau.");
        }

        // Dựa vào action để kiểm tra quyền và gọi hàm xử lý tương ứng.
        String action = request.getAction().trim().toUpperCase();
        String token = request.getToken();
        Object data = request.getData();

        switch (action) {
            // === Public (F01) ===
            case ProtocolConstants.ACTION_PING:
                return Response.ok("PONG", authService.ping());
            case ProtocolConstants.ACTION_LOGIN:
                return Response.ok("Dang nhap thanh cong.", authService.login(data));

            // === Da dang nhap (ADMIN hoac TENANT) ===
            case ProtocolConstants.ACTION_LOGOUT: {
                SessionInfo session = requireAuth(token);
                authService.logout(session);
                return Response.ok("Dang xuat thanh cong.", null);
            }
            case ProtocolConstants.ACTION_GET_CURRENT_USER: {
                SessionInfo session = requireAuth(token);
                return Response.ok("Lay thong tin nguoi dung thanh cong.", authService.getCurrentUser(session));
            }
            case ProtocolConstants.ACTION_CHANGE_PASSWORD: {
                SessionInfo session = requireAuth(token);
                authService.changePassword(session, data);
                return Response.ok("Doi mat khau thanh cong.", null);
            }
            case ProtocolConstants.ACTION_GET_INVOICE_DETAIL: {
                SessionInfo session = requireAuth(token);
                return Response.ok("Lay chi tiet hoa don thanh cong.", invoiceService.getInvoiceDetail(session, data));
            }
            case ProtocolConstants.ACTION_GET_PAYMENTS_BY_INVOICE: {
                SessionInfo session = requireAuth(token);
                return Response.ok("Lay danh sach thanh toan theo hoa don thanh cong.",
                        paymentService.getPaymentsByInvoice(session, data));
            }
            case ProtocolConstants.ACTION_GET_MY_NOTIFICATIONS: {
                SessionInfo session = requireAuth(token);
                return Response.ok("Lay danh sach thong bao thanh cong.",
                        notificationService.getMyNotifications(session));
            }
            case ProtocolConstants.ACTION_MARK_NOTIFICATION_READ: {
                SessionInfo session = requireAuth(token);
                return Response.ok("Da danh dau da doc.", notificationService.markAsRead(session, data));
            }

            // === Cong nguoi thue (F09 - TENANT) ===
            case ProtocolConstants.ACTION_GET_MY_PROFILE: {
                SessionInfo session = requireTenant(token);
                return Response.ok("Lay ho so thanh cong.", tenantPortalService.getMyProfile(session));
            }
            case ProtocolConstants.ACTION_GET_MY_CONTRACTS: {
                SessionInfo session = requireTenant(token);
                return Response.ok("Lay danh sach hop dong thanh cong.", tenantPortalService.getMyContracts(session));
            }
            case ProtocolConstants.ACTION_GET_MY_INVOICES: {
                SessionInfo session = requireTenant(token);
                return Response.ok("Lay danh sach hoa don thanh cong.", tenantPortalService.getMyInvoices(session));
            }
            case ProtocolConstants.ACTION_GET_MY_PAYMENTS: {
                SessionInfo session = requireTenant(token);
                return Response.ok("Lay lich su thanh toan thanh cong.", tenantPortalService.getMyPayments(session));
            }

            // === Quan ly phong (F02 - ADMIN) ===
            case ProtocolConstants.ACTION_GET_ALL_ROOMS:
                requireAdmin(token);
                return Response.ok("Lay danh sach phong thanh cong.", roomService.getAllRooms());
            case ProtocolConstants.ACTION_GET_ROOM_BY_ID:
                requireAdmin(token);
                return Response.ok("Lay thong tin phong thanh cong.", roomService.getRoomById(data));
            case ProtocolConstants.ACTION_SEARCH_ROOMS:
                requireAdmin(token);
                return Response.ok("Tim kiem phong thanh cong.", roomService.searchRooms(data));
            case ProtocolConstants.ACTION_ADD_ROOM:
                requireAdmin(token);
                return Response.ok("Them phong thanh cong.", roomService.addRoom(data));
            case ProtocolConstants.ACTION_UPDATE_ROOM:
                requireAdmin(token);
                return Response.ok("Cap nhat phong thanh cong.", roomService.updateRoom(data));
            case ProtocolConstants.ACTION_DELETE_ROOM:
                requireAdmin(token);
                roomService.deleteRoom(data);
                return Response.ok("Xoa phong thanh cong.", null);

            // === Quan ly nguoi thue (F03 - ADMIN) ===
            case ProtocolConstants.ACTION_GET_ALL_TENANTS:
                requireAdmin(token);
                return Response.ok("Lay danh sach nguoi thue thanh cong.", tenantService.getAllTenants());
            case ProtocolConstants.ACTION_GET_TENANT_BY_ID:
                requireAdmin(token);
                return Response.ok("Lay thong tin nguoi thue thanh cong.", tenantService.getTenantById(data));
            case ProtocolConstants.ACTION_SEARCH_TENANTS:
                requireAdmin(token);
                return Response.ok("Tim kiem nguoi thue thanh cong.", tenantService.searchTenants(data));
            case ProtocolConstants.ACTION_ADD_TENANT:
                requireAdmin(token);
                return Response.ok("Them nguoi thue thanh cong.", tenantService.addTenant(data));
            case ProtocolConstants.ACTION_UPDATE_TENANT:
                requireAdmin(token);
                return Response.ok("Cap nhat nguoi thue thanh cong.", tenantService.updateTenant(data));
            case ProtocolConstants.ACTION_DELETE_TENANT:
                requireAdmin(token);
                tenantService.deleteTenant(data);
                return Response.ok("Xoa nguoi thue thanh cong.", null);

            // === Quan ly hop dong (F04 - ADMIN) ===
            case ProtocolConstants.ACTION_GET_ALL_CONTRACTS:
                requireAdmin(token);
                return Response.ok("Lay danh sach hop dong thanh cong.", contractService.getAllContracts());
            case ProtocolConstants.ACTION_GET_CONTRACT_BY_ID:
                requireAdmin(token);
                return Response.ok("Lay thong tin hop dong thanh cong.", contractService.getContractById(data));
            case ProtocolConstants.ACTION_CREATE_CONTRACT: {
                SessionInfo session = requireAdmin(token);
                return Response.ok("Tao hop dong thanh cong.", contractService.createContract(session, data));
            }
            case ProtocolConstants.ACTION_UPDATE_CONTRACT:
                requireAdmin(token);
                return Response.ok("Cap nhat hop dong thanh cong.", contractService.updateContract(data));
            case ProtocolConstants.ACTION_ACTIVATE_CONTRACT:
                requireAdmin(token);
                return Response.ok("Kich hoat hop dong thanh cong.", contractService.activateContract(data));
            case ProtocolConstants.ACTION_END_CONTRACT:
                requireAdmin(token);
                return Response.ok("Ket thuc hop dong thanh cong.", contractService.endContract(data));
            case ProtocolConstants.ACTION_TERMINATE_CONTRACT:
                requireAdmin(token);
                return Response.ok("Cham dut hop dong thanh cong.", contractService.terminateContract(data));

            // === Quan ly dien nuoc (Utility - ADMIN) ===
            case ProtocolConstants.ACTION_GET_UTILITY_RATES:
                requireAdmin(token);
                return Response.ok("Lay danh sach don gia thanh cong.", utilityService.getRates());
            case ProtocolConstants.ACTION_ADD_UTILITY_RATE: {
                SessionInfo session = requireAdmin(token);
                return Response.ok("Them don gia thanh cong.", utilityService.addRate(session, data));
            }
            case ProtocolConstants.ACTION_GET_UTILITY_METERS:
                requireAdmin(token);
                return Response.ok("Lay danh sach dong ho thanh cong.", utilityService.getMeters());
            case ProtocolConstants.ACTION_ADD_UTILITY_METER:
                requireAdmin(token);
                return Response.ok("Them dong ho thanh cong.", utilityService.addMeter(data));
            case ProtocolConstants.ACTION_GET_UTILITY_READINGS:
                requireAdmin(token);
                return Response.ok("Lay danh sach chi so dien nuoc thanh cong.", utilityService.getReadings());
            case ProtocolConstants.ACTION_RECORD_UTILITY_READING: {
                SessionInfo session = requireAdmin(token);
                return Response.ok("Ghi chi so dien nuoc thanh cong.", utilityService.recordReading(session, data));
            }

            // === Quan ly hoa don (F05 - ADMIN) ===
            case ProtocolConstants.ACTION_GET_ALL_INVOICES:
                requireAdmin(token);
                return Response.ok("Lay danh sach hoa don thanh cong.", invoiceService.getAllInvoices());
            case ProtocolConstants.ACTION_CREATE_INVOICE: {
                SessionInfo session = requireAdmin(token);
                return Response.ok("Lap hoa don thanh cong.", invoiceService.createInvoice(session, data));
            }
            case ProtocolConstants.ACTION_ISSUE_INVOICE:
                requireAdmin(token);
                return Response.ok("Phat hanh hoa don thanh cong.", invoiceService.issueInvoice(data));
            case ProtocolConstants.ACTION_CANCEL_INVOICE:
                requireAdmin(token);
                return Response.ok("Huy hoa don thanh cong.", invoiceService.cancelInvoice(data));

            // === Quan ly thanh toan (F06 - ADMIN) ===
            case ProtocolConstants.ACTION_GET_ALL_PAYMENTS:
                requireAdmin(token);
                return Response.ok("Lay danh sach thanh toan thanh cong.", paymentService.getAllPayments());
            case ProtocolConstants.ACTION_RECORD_PAYMENT: {
                SessionInfo session = requireAdmin(token);
                return Response.ok("Ghi nhan thanh toan thanh cong.", paymentService.recordPayment(session, data));
            }
            case ProtocolConstants.ACTION_VOID_PAYMENT:
                requireAdmin(token);
                return Response.ok("Huy giao dich thanh toan thanh cong.", paymentService.voidPayment(data));

            // === Quan ly tai khoan (F07 - ADMIN) ===
            case ProtocolConstants.ACTION_GET_ALL_USERS:
                requireAdmin(token);
                return Response.ok("Lay danh sach tai khoan thanh cong.", userService.getAllUsers());
            case ProtocolConstants.ACTION_CREATE_USER:
                requireAdmin(token);
                return Response.ok("Tao tai khoan thanh cong.", userService.createUser(data));
            case ProtocolConstants.ACTION_UPDATE_USER_STATUS: {
                SessionInfo session = requireAdmin(token);
                return Response.ok("Cap nhat trang thai tai khoan thanh cong.",
                        userService.updateUserStatus(session, data));
            }
            case ProtocolConstants.ACTION_RESET_PASSWORD:
                requireAdmin(token);
                userService.resetPassword(data);
                return Response.ok("Dat lai mat khau thanh cong.", null);

            // === Thong ke (F08 - ADMIN) ===
            case ProtocolConstants.ACTION_GET_DASHBOARD_SUMMARY:
                requireAdmin(token);
                return Response.ok("Lay thong ke tong quan thanh cong.", dashboardService.getSummary());
            case ProtocolConstants.ACTION_GET_OVERDUE_INVOICES:
                requireAdmin(token);
                return Response.ok("Lay danh sach hoa don qua han thanh cong.", dashboardService.getOverdueInvoices());

            // === Thong bao (ADMIN) ===
            case ProtocolConstants.ACTION_GET_ALL_NOTIFICATIONS:
                requireAdmin(token);
                return Response.ok("Lay danh sach thong bao thanh cong.", notificationService.getAllNotifications());
            case ProtocolConstants.ACTION_CREATE_NOTIFICATION:
                requireAdmin(token);
                return Response.ok("Gui thong bao thanh cong.", notificationService.createNotification(data));

            default:
                return Response.error(ProtocolConstants.CODE_BAD_REQUEST,
                        "Hanh dong khong duoc ho tro: " + action);
        }
    }

    private SessionInfo requireAuth(String token) {
        return tokenManager.validateToken(token);
    }

    private SessionInfo requireAdmin(String token) {
        SessionInfo session = requireAuth(token);
        if (session.getRole() != UserRole.ADMIN) {
            throw ServerException.forbidden("Chuc nang nay chi danh cho quan tri vien (ADMIN).");
        }
        return session;
    }

    private SessionInfo requireTenant(String token) {
        SessionInfo session = requireAuth(token);
        if (session.getRole() != UserRole.TENANT) {
            throw ServerException.forbidden("Chuc nang nay chi danh cho nguoi thue (TENANT).");
        }
        return session;
    }
}
