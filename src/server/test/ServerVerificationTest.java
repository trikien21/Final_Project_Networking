package server.test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import client.config.ClientConfig;
import client.network.SocketClient;
import client.controller.TenantPortalController;
import common.dto.Request;
import common.dto.Response;
import common.enums.ContractStatus;
import common.enums.InvoiceItemType;
import common.enums.InvoiceStatus;
import common.enums.RoomStatus;
import common.enums.UserRole;
import common.enums.UserStatus;
import common.model.Contract;
import common.model.Invoice;
import common.model.InvoiceDetail;
import common.model.Room;
import common.model.User;
import common.protocol.JsonUtil;
import common.protocol.ProtocolConstants;
import server.exception.ServerException;
import server.network.RequestDispatcher;
import server.security.PasswordUtil;
import server.security.SessionInfo;
import server.security.TokenManager;

/**
 * Mặc định chạy kiểm thử không cần MySQL.
 * --live có ghi dữ liệu, chỉ chạy trên Server thử nghiệm với dữ liệu mẫu mới.
 */
public class ServerVerificationTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        boolean liveMode = args.length > 0 && "--live".equalsIgnoreCase(args[0]);
        if (liveMode) {
            runLiveTests();
        } else {
            runOfflineTests();
        }

        System.out.println("==========================================");
        System.out.println("Ket qua: " + passed + " PASS, " + failed + " FAIL");
        System.out.println("==========================================");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void runOfflineTests() throws Exception {
        System.out.println("--- Chay Offline Unit Tests ---");

        // Dùng ngày cố định để kết quả không phụ thuộc ngày chạy bài.
        LocalDate today = LocalDate.of(2026, 12, 28);
        Map<String, Object> bill = mapOf("invoiceCode", "HD01", "status", "ISSUED", "dueDate", "2026-12-31");
        check("Reminder at 3 days", TenantPortalController.paymentReminder(List.of(bill), today).contains("HD01"));
        check("No reminder at 4 days", TenantPortalController.paymentReminder(List.of(bill), today.minusDays(1)).isEmpty());
        bill.put("status", "PARTIALLY_PAID");
        check("Overdue balance", TenantPortalController.paymentReminder(List.of(bill), today.plusDays(4)).contains("đã quá hạn"));
        for (String status : List.of("PAID", "DRAFT", "CANCELLED")) {
            bill.put("status", status);
            check("No reminder for " + status, TenantPortalController.paymentReminder(List.of(bill), today).isEmpty());
        }

        // 1. PasswordUtil
        String hash1 = PasswordUtil.hash("admin123");
        String hash2 = PasswordUtil.hash("admin123");
        check("PasswordUtil hash random salt khac nhau", !hash1.equals(hash2));
        check("PasswordUtil verify dung mat khau", PasswordUtil.verify("admin123", hash1));
        check("PasswordUtil verify sai mat khau", !PasswordUtil.verify("wrong", hash1));
        check("PasswordUtil verify hash loi", !PasswordUtil.verify("admin123", "invalid-hash"));

        // 2. TokenManager
        TokenManager tm = new TokenManager(60);
        User admin = new User();
        admin.setUserId(1L);
        admin.setUsername("admin");
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);

        String token = tm.createSession(admin);
        SessionInfo session = tm.validateToken(token);
        check("TokenManager validate hop le", session.getUserId().equals(1L) && session.isAdmin());

        expectServerError("TokenManager tu choi token rong", ProtocolConstants.CODE_UNAUTHORIZED,
                () -> tm.validateToken(""));
        expectServerError("TokenManager tu choi token sai", ProtocolConstants.CODE_UNAUTHORIZED,
                () -> tm.validateToken("bad-token"));

        tm.invalidateByUserId(1L);
        expectServerError("TokenManager revoke theo userId", ProtocolConstants.CODE_UNAUTHORIZED,
                () -> tm.validateToken(token));

        // 3. JsonUtil round-trip DTO & Models
        Room room = new Room();
        room.setRoomId(10L);
        room.setRoomCode("P999");
        room.setFloor(9);
        room.setAreaM2(new BigDecimal("25.50"));
        room.setBaseRent(new BigDecimal("4000000.00"));
        room.setMaxOccupants(2);
        room.setStatus(RoomStatus.AVAILABLE);
        room.setCreatedAt(LocalDateTime.of(2026, 12, 28, 10, 30, 0));

        String roomJson = JsonUtil.toJson(Response.ok("OK", room));
        Response parsedRes = JsonUtil.fromJson(roomJson, Response.class);
        Room parsedRoom = JsonUtil.convertValue(parsedRes.getData(), Room.class);
        check("JsonUtil round-trip Room", "P999".equals(parsedRoom.getRoomCode())
                && parsedRoom.getStatus() == RoomStatus.AVAILABLE
                && parsedRoom.getCreatedAt().equals(room.getCreatedAt()));

        Contract contract = new Contract();
        contract.setContractId(1L);
        contract.setContractCode("HD-TEST");
        contract.setStartDate(LocalDate.of(2026, 1, 1));
        contract.setEndDate(LocalDate.of(2026, 12, 31));
        contract.setStatus(ContractStatus.ACTIVE);
        contract.setRoomCode("P101");
        contract.setTenantName("Nguyen Van An");
        String contractJson = JsonUtil.toJson(contract);
        Contract parsedContract = JsonUtil.fromJson(contractJson, Contract.class);
        check("JsonUtil round-trip Contract kem roomCode/tenantName",
                "P101".equals(parsedContract.getRoomCode())
                        && "Nguyen Van An".equals(parsedContract.getTenantName())
                        && parsedContract.getStartDate().equals(LocalDate.of(2026, 1, 1)));

        InvoiceDetail detail = new InvoiceDetail();
        detail.setItemType(InvoiceItemType.RENT);
        detail.setDescription("Tien phong");
        detail.setQuantity(BigDecimal.ONE);
        detail.setUnitPrice(new BigDecimal("3000000.00"));
        detail.setLineTotal(new BigDecimal("3000000.00"));
        Invoice inv = new Invoice();
        inv.setInvoiceCode("INV-TEST");
        inv.setStatus(InvoiceStatus.ISSUED);
        inv.setDetails(Arrays.asList(detail));
        inv.setPaidAmount(BigDecimal.ZERO);
        inv.setRemainingAmount(new BigDecimal("3000000.00"));
        String invJson = JsonUtil.toJson(inv);
        Invoice parsedInv = JsonUtil.fromJson(invJson, Invoice.class);
        check("JsonUtil round-trip Invoice kem details",
                parsedInv.getDetails() != null && parsedInv.getDetails().size() == 1
                        && parsedInv.getRemainingAmount().compareTo(new BigDecimal("3000000.00")) == 0);

        // 4. RequestDispatcher RBAC & validation (khong can DB)
        server.service.AuthService dummyAuth = new server.service.AuthService(null, null, tm);
        RequestDispatcher dispatcher = new RequestDispatcher(
                tm, dummyAuth, null, null, null, null, null, null, null, null, null, null);

        Response pingRes = dispatcher.dispatch(new Request(ProtocolConstants.ACTION_PING, null));
        check("Dispatcher PING tra PONG", pingRes.isSuccess() && "PONG".equals(pingRes.getData()));

        Response unknownRes = dispatcher.dispatch(new Request("UNKNOWN_ACTION", null));
        check("Dispatcher tu choi action la voi BAD_REQUEST",
                !unknownRes.isSuccess() && ProtocolConstants.CODE_BAD_REQUEST.equals(unknownRes.getCode()));

        Response missingActionRes = dispatcher.dispatch(new Request("", null));
        check("Dispatcher tu choi action rong voi BAD_REQUEST",
                !missingActionRes.isSuccess() && ProtocolConstants.CODE_BAD_REQUEST.equals(missingActionRes.getCode()));

        expectServerError("Dispatcher chan GET_ALL_ROOMS khong co token", ProtocolConstants.CODE_UNAUTHORIZED,
                () -> dispatcher.dispatch(new Request(ProtocolConstants.ACTION_GET_ALL_ROOMS, null)));

        User tenant = new User();
        tenant.setUserId(2L);
        tenant.setUsername("tenant_an");
        tenant.setRole(UserRole.TENANT);
        tenant.setTenantId(1L);
        tenant.setStatus(UserStatus.ACTIVE);
        String tenantToken = tm.createSession(tenant);

        expectServerError("Dispatcher chan TENANT goi API ADMIN", ProtocolConstants.CODE_FORBIDDEN,
                () -> dispatcher.dispatch(new Request(ProtocolConstants.ACTION_GET_ALL_ROOMS, tenantToken, null)));

        String adminToken = tm.createSession(admin);
        expectServerError("Dispatcher chan ADMIN goi API TENANT-only", ProtocolConstants.CODE_FORBIDDEN,
                () -> dispatcher.dispatch(new Request(ProtocolConstants.ACTION_GET_MY_PROFILE, adminToken, null)));
    }

    @SuppressWarnings("unchecked")
    private static void runLiveTests() throws Exception {
        System.out.println("--- Chay Live Integration Tests qua TCP ---");
        ClientConfig cfg = ClientConfig.load();
        SocketClient client = new SocketClient(cfg);
        client.connect();

        try {
            // 1. PING & LOGIN
            Response ping = client.send(new Request(ProtocolConstants.ACTION_PING, null));
            check("PING", ping.isSuccess() && "PONG".equals(ping.getData()));

            Response badLogin = client.send(new Request(ProtocolConstants.ACTION_LOGIN, mapOf("username", "admin", "password", "wrong")));
            check("LOGIN sai mat khau -> UNAUTHORIZED",
                    !badLogin.isSuccess() && ProtocolConstants.CODE_UNAUTHORIZED.equals(badLogin.getCode()));

            Response lockedLogin = client.send(new Request(ProtocolConstants.ACTION_LOGIN, mapOf("username", "tenant_binh", "password", "tenant123")));
            check("LOGIN tai khoan LOCKED -> FORBIDDEN",
                    !lockedLogin.isSuccess() && ProtocolConstants.CODE_FORBIDDEN.equals(lockedLogin.getCode()));

            Response adminLogin = client.send(new Request(ProtocolConstants.ACTION_LOGIN, mapOf("username", "admin", "password", "admin123")));
            check("LOGIN admin thanh cong", adminLogin.isSuccess());
            Map<String, Object> adminPayload = (Map<String, Object>) adminLogin.getData();
            String adminToken = String.valueOf(adminPayload.get("token"));
            Map<String, Object> adminUser = (Map<String, Object>) adminPayload.get("user");
            check("User tra ve khong chua passwordHash", !adminUser.containsKey("passwordHash"));

            Response tenantLogin = client.send(new Request(ProtocolConstants.ACTION_LOGIN, mapOf("username", "tenant_an", "password", "tenant123")));
            check("LOGIN tenant_an thanh cong", tenantLogin.isSuccess());
            String tenantToken = String.valueOf(((Map<String, Object>) tenantLogin.getData()).get("token"));

            // 2. RBAC
            Response forbidden = client.send(new Request(ProtocolConstants.ACTION_GET_ALL_ROOMS, tenantToken, null));
            check("TENANT goi GET_ALL_ROOMS -> FORBIDDEN",
                    !forbidden.isSuccess() && ProtocolConstants.CODE_FORBIDDEN.equals(forbidden.getCode()));

            // 3. F01
            check("GET_CURRENT_USER", client.send(new Request(ProtocolConstants.ACTION_GET_CURRENT_USER, adminToken, null)).isSuccess());

            // 4. F02 Rooms CRUD
            check("GET_ALL_ROOMS", client.send(new Request(ProtocolConstants.ACTION_GET_ALL_ROOMS, adminToken, null)).isSuccess());
            check("SEARCH_ROOMS", client.send(new Request(ProtocolConstants.ACTION_SEARCH_ROOMS, adminToken, mapOf("keyword", "P10", "status", ""))).isSuccess());
            Response addedRoomRes = client.send(new Request(ProtocolConstants.ACTION_ADD_ROOM, adminToken,
                    mapOf("roomCode", "T901", "floor", 9, "areaM2", 25, "baseRent", 4000000, "maxOccupants", 2, "status", "AVAILABLE", "description", "Test room")));
            check("ADD_ROOM", addedRoomRes.isSuccess());
            Long testRoomId = ((Number) ((Map<String, Object>) addedRoomRes.getData()).get("roomId")).longValue();
            check("GET_ROOM_BY_ID", client.send(new Request(ProtocolConstants.ACTION_GET_ROOM_BY_ID, adminToken, mapOf("roomId", testRoomId))).isSuccess());
            check("UPDATE_ROOM", client.send(new Request(ProtocolConstants.ACTION_UPDATE_ROOM, adminToken,
                    mapOf("roomId", testRoomId, "roomCode", "T901", "floor", 9, "areaM2", 28, "baseRent", 4200000, "maxOccupants", 2, "status", "AVAILABLE", "description", "Updated"))).isSuccess());
            Response dupRoom = client.send(new Request(ProtocolConstants.ACTION_ADD_ROOM, adminToken,
                    mapOf("roomCode", "T901", "baseRent", 4000000, "maxOccupants", 2)));
            check("ADD_ROOM trung roomCode -> CONFLICT", !dupRoom.isSuccess() && ProtocolConstants.CODE_CONFLICT.equals(dupRoom.getCode()));
            Response delUsedRoom = client.send(new Request(ProtocolConstants.ACTION_DELETE_ROOM, adminToken, mapOf("roomId", 1L)));
            check("DELETE_ROOM dang co hop dong -> CONFLICT (DB-07)", !delUsedRoom.isSuccess() && ProtocolConstants.CODE_CONFLICT.equals(delUsedRoom.getCode()));

            // 5. F03 Tenants CRUD
            check("GET_ALL_TENANTS", client.send(new Request(ProtocolConstants.ACTION_GET_ALL_TENANTS, adminToken, null)).isSuccess());
            check("SEARCH_TENANTS", client.send(new Request(ProtocolConstants.ACTION_SEARCH_TENANTS, adminToken, mapOf("keyword", "An"))).isSuccess());
            Response addedTenantRes = client.send(new Request(ProtocolConstants.ACTION_ADD_TENANT, adminToken,
                    mapOf("fullName", "Test Tenant", "nationalId", "999999999001", "phone", "0900111222", "email", "test@mail.com", "status", "ACTIVE")));
            check("ADD_TENANT", addedTenantRes.isSuccess());
            Long testTenantId = ((Number) ((Map<String, Object>) addedTenantRes.getData()).get("tenantId")).longValue();
            check("GET_TENANT_BY_ID", client.send(new Request(ProtocolConstants.ACTION_GET_TENANT_BY_ID, adminToken, mapOf("tenantId", testTenantId))).isSuccess());
            check("UPDATE_TENANT", client.send(new Request(ProtocolConstants.ACTION_UPDATE_TENANT, adminToken,
                    mapOf("tenantId", testTenantId, "fullName", "Test Tenant Updated", "nationalId", "999999999001", "phone", "0900111222", "status", "ACTIVE"))).isSuccess());

            // 6. F04 Contracts + DB-02 + DB-03
            check("GET_ALL_CONTRACTS", client.send(new Request(ProtocolConstants.ACTION_GET_ALL_CONTRACTS, adminToken, null)).isSuccess());
            Response badDates = client.send(new Request(ProtocolConstants.ACTION_CREATE_CONTRACT, adminToken,
                    mapOf("contractCode", "HD-BAD", "roomId", testRoomId, "tenantId", testTenantId,
                            "startDate", "2026-06-01", "endDate", "2026-05-01", "monthlyRent", 4000000, "depositAmount", 0, "paymentDueDay", 5)));
            check("CREATE_CONTRACT endDate < startDate -> VALIDATION_ERROR (DB-02)",
                    !badDates.isSuccess() && ProtocolConstants.CODE_VALIDATION_ERROR.equals(badDates.getCode()));

            Response cRes = client.send(new Request(ProtocolConstants.ACTION_CREATE_CONTRACT, adminToken,
                    mapOf("contractCode", "HD-TEST-901", "roomId", testRoomId, "tenantId", testTenantId,
                            "startDate", "2026-01-01", "endDate", "2026-12-31", "monthlyRent", 4000000, "depositAmount", 4000000, "paymentDueDay", 5, "status", "DRAFT")));
            check("CREATE_CONTRACT DRAFT", cRes.isSuccess());
            Long testContractId = ((Number) ((Map<String, Object>) cRes.getData()).get("contractId")).longValue();
            check("ACTIVATE_CONTRACT", client.send(new Request(ProtocolConstants.ACTION_ACTIVATE_CONTRACT, adminToken, mapOf("contractId", testContractId))).isSuccess());

            Response overlapRes = client.send(new Request(ProtocolConstants.ACTION_CREATE_CONTRACT, adminToken,
                    mapOf("contractCode", "HD-TEST-OVERLAP", "roomId", testRoomId, "tenantId", testTenantId,
                            "startDate", "2026-06-01", "endDate", "2027-01-01", "monthlyRent", 4000000, "status", "ACTIVE")));
            check("CREATE_CONTRACT trung lich ACTIVE -> CONFLICT (DB-03)",
                    !overlapRes.isSuccess() && ProtocolConstants.CODE_CONFLICT.equals(overlapRes.getCode()));

            // 7. Utility + DB-04 + DB-05
            check("GET_UTILITY_RATES", client.send(new Request(ProtocolConstants.ACTION_GET_UTILITY_RATES, adminToken, null)).isSuccess());
            check("GET_UTILITY_METERS", client.send(new Request(ProtocolConstants.ACTION_GET_UTILITY_METERS, adminToken, null)).isSuccess());
            check("GET_UTILITY_READINGS", client.send(new Request(ProtocolConstants.ACTION_GET_UTILITY_READINGS, adminToken, null)).isSuccess());
            Response badReading = client.send(new Request(ProtocolConstants.ACTION_RECORD_UTILITY_READING, adminToken,
                    mapOf("meterId", 1L, "contractId", 1L, "rateId", 1L, "billingMonth", "2026-12-01", "readingDate", "2026-12-28",
                            "previousReading", 100, "currentReading", 90, "unitPrice", 3500)));
            check("RECORD_UTILITY_READING curr < prev -> VALIDATION_ERROR (DB-04)",
                    !badReading.isSuccess() && ProtocolConstants.CODE_VALIDATION_ERROR.equals(badReading.getCode()));

            Response wrongPrice = client.send(new Request(ProtocolConstants.ACTION_RECORD_UTILITY_READING, adminToken,
                    mapOf("meterId", 1L, "contractId", 1L, "rateId", 1L, "billingMonth", "2026-12-01",
                            "readingDate", "2026-12-28", "previousReading", 210, "currentReading", 220, "unitPrice", 1)));
            check("Reject wrong utility price", ProtocolConstants.CODE_VALIDATION_ERROR.equals(wrongPrice.getCode()));
            Response reading = client.send(new Request(ProtocolConstants.ACTION_RECORD_UTILITY_READING, adminToken,
                    mapOf("meterId", 1L, "contractId", 1L, "rateId", 1L, "billingMonth", "2026-12-01",
                            "readingDate", "2026-12-28", "previousReading", 210, "currentReading", 220)));
            check("Use stored rate", reading.isSuccess()
                    && ((Number) ((Map<?, ?>) reading.getData()).get("amount")).doubleValue() == 35000);

            Response mine = client.send(new Request(ProtocolConstants.ACTION_GET_MY_INVOICES, tenantToken, null));
            check("Hide draft in tenant list", mine.isSuccess() && ((List<?>) mine.getData()).size() == 1);
            Response hidden = client.send(new Request(ProtocolConstants.ACTION_GET_INVOICE_DETAIL, tenantToken,
                    mapOf("invoiceId", 2L)));
            check("Hide draft details", ProtocolConstants.CODE_FORBIDDEN.equals(hidden.getCode()));

            // 8. Invoice + Concurrent Payment (DB-06, DB-08, DB-09 + SELECT FOR UPDATE)
            Map<String, Object> detailItem = mapOf("itemType", "RENT", "description", "Test rent", "quantity", 1, "unit", "thang", "unitPrice", 1000000);
            List<Map<String, Object>> details = new ArrayList<>();
            details.add(detailItem);
            Response invRes = client.send(new Request(ProtocolConstants.ACTION_CREATE_INVOICE, adminToken,
                    mapOf("invoiceCode", "INV-TEST-901", "contractId", testContractId, "billingMonth", "2026-12-01",
                            "dueDate", LocalDate.now().minusDays(1).toString(), "status", "DRAFT", "details", details)));
            check("CREATE_INVOICE DRAFT", invRes.isSuccess() && ((Map<?, ?>) invRes.getData()).get("issuedDate") == null);
            Long testInvoiceId = ((Number) ((Map<String, Object>) invRes.getData()).get("invoiceId")).longValue();
            Response overdue = client.send(new Request(ProtocolConstants.ACTION_ISSUE_INVOICE, adminToken,
                    mapOf("invoiceId", testInvoiceId)));
            check("No backdating", ProtocolConstants.CODE_VALIDATION_ERROR.equals(overdue.getCode()));
            Response issued = client.send(new Request(ProtocolConstants.ACTION_ISSUE_INVOICE, adminToken,
                    mapOf("invoiceId", testInvoiceId, "dueDate", LocalDate.now().plusDays(5).toString())));
            check("Issue with new deadline", issued.isSuccess()
                    && LocalDate.now().toString().equals(((Map<?, ?>) issued.getData()).get("issuedDate"))
                    && LocalDate.now().plusDays(5).toString().equals(((Map<?, ?>) issued.getData()).get("dueDate")));

            Map<String, Object> edit = new java.util.LinkedHashMap<>((Map<String, Object>) cRes.getData());
            edit.put("status", "ACTIVE");
            edit.put("tenantId", 1L);
            Response changed = client.send(new Request(ProtocolConstants.ACTION_UPDATE_CONTRACT, adminToken, edit));
            check("Keep invoice owner", ProtocolConstants.CODE_CONFLICT.equals(changed.getCode()));
            edit.put("tenantId", testTenantId);
            edit.put("paymentDueDay", 12);
            check("Allow due day change", client.send(new Request(ProtocolConstants.ACTION_UPDATE_CONTRACT, adminToken, edit)).isSuccess());

            Response dupInv = client.send(new Request(ProtocolConstants.ACTION_CREATE_INVOICE, adminToken,
                    mapOf("invoiceCode", "INV-TEST-902", "contractId", testContractId, "billingMonth", "2026-12-01",
                            "dueDate", "2027-01-05", "status", "DRAFT", "details", details)));
            check("CREATE_INVOICE trung ky -> CONFLICT (DB-06)",
                    !dupInv.isSuccess() && ProtocolConstants.CODE_CONFLICT.equals(dupInv.getCode()));

            // Test 2 thread thanh toan dong thoi 700,000 vao hoa don 1,000,000 -> chi 1 thread thanh cong!
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch startGate = new CountDownLatch(1);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);
            Future<?> f1 = pool.submit(() -> concurrentPay(cfg, adminToken, "PAY-CONC-1", testInvoiceId, startGate, successCount, failCount));
            Future<?> f2 = pool.submit(() -> concurrentPay(cfg, adminToken, "PAY-CONC-2", testInvoiceId, startGate, successCount, failCount));
            startGate.countDown();
            f1.get();
            f2.get();
            pool.shutdown();
            check("Concurrent RECORD_PAYMENT chong tra vuot so du (DB-09)",
                    successCount.get() == 1 && failCount.get() == 1);

            Response cancelPaid = client.send(new Request(ProtocolConstants.ACTION_CANCEL_INVOICE, adminToken, mapOf("invoiceId", testInvoiceId)));
            check("CANCEL_INVOICE da co thanh toan -> CONFLICT (DB-08)",
                    !cancelPaid.isSuccess() && ProtocolConstants.CODE_CONFLICT.equals(cancelPaid.getCode()));

            // 9. Dashboard, Users, Notifications, Tenant Portal
            Response sumRes = client.send(new Request(ProtocolConstants.ACTION_GET_DASHBOARD_SUMMARY, adminToken, null));
            check("GET_DASHBOARD_SUMMARY", sumRes.isSuccess() && ((Map<String, Object>) sumRes.getData()).containsKey("totalRevenue"));
            check("GET_OVERDUE_INVOICES", client.send(new Request(ProtocolConstants.ACTION_GET_OVERDUE_INVOICES, adminToken, null)).isSuccess());
            check("GET_ALL_USERS", client.send(new Request(ProtocolConstants.ACTION_GET_ALL_USERS, adminToken, null)).isSuccess());
            Response badUser = client.send(new Request(ProtocolConstants.ACTION_CREATE_USER, adminToken,
                    mapOf("username", "bad_admin", "password", "123456", "role", "ADMIN", "tenantId", 1L)));
            check("CREATE_USER ADMIN co tenantId -> VALIDATION_ERROR (DB-01)",
                    !badUser.isSuccess() && ProtocolConstants.CODE_VALIDATION_ERROR.equals(badUser.getCode()));

            check("GET_ALL_NOTIFICATIONS", client.send(new Request(ProtocolConstants.ACTION_GET_ALL_NOTIFICATIONS, adminToken, null)).isSuccess());
            check("GET_MY_NOTIFICATIONS", client.send(new Request(ProtocolConstants.ACTION_GET_MY_NOTIFICATIONS, tenantToken, null)).isSuccess());
            check("GET_MY_PROFILE", client.send(new Request(ProtocolConstants.ACTION_GET_MY_PROFILE, tenantToken, null)).isSuccess());
            check("GET_MY_CONTRACTS", client.send(new Request(ProtocolConstants.ACTION_GET_MY_CONTRACTS, tenantToken, null)).isSuccess());
            check("GET_MY_INVOICES", client.send(new Request(ProtocolConstants.ACTION_GET_MY_INVOICES, tenantToken, null)).isSuccess());
            check("GET_MY_PAYMENTS", client.send(new Request(ProtocolConstants.ACTION_GET_MY_PAYMENTS, tenantToken, null)).isSuccess());

            // 10. LOGOUT
            check("LOGOUT", client.send(new Request(ProtocolConstants.ACTION_LOGOUT, tenantToken, null)).isSuccess());
            Response afterLogout = client.send(new Request(ProtocolConstants.ACTION_GET_MY_PROFILE, tenantToken, null));
            check("Token sau LOGOUT -> UNAUTHORIZED",
                    !afterLogout.isSuccess() && ProtocolConstants.CODE_UNAUTHORIZED.equals(afterLogout.getCode()));
        } finally {
            client.close();
        }
    }

    private static void concurrentPay(
            ClientConfig cfg, String token, String code, Long invoiceId,
            CountDownLatch gate, AtomicInteger ok, AtomicInteger fail) {
        SocketClient sc = new SocketClient(cfg);
        try {
            sc.connect();
            gate.await();
            Response res = sc.send(new Request(ProtocolConstants.ACTION_RECORD_PAYMENT, token,
                    mapOf("paymentCode", code, "invoiceId", invoiceId, "amount", 700000, "paymentMethod", "CASH")));
            if (res.isSuccess()) {
                ok.incrementAndGet();
            } else {
                fail.incrementAndGet();
            }
        } catch (Exception e) {
            fail.incrementAndGet();
        } finally {
            sc.close();
        }
    }

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("[PASS] " + name);
        } else {
            failed++;
            System.err.println("[FAIL] " + name);
        }
    }

    private static void expectServerError(String name, String expectedCode, Runnable action) {
        try {
            action.run();
            failed++;
            System.err.println("[FAIL] " + name + " (khong nem loi)");
        } catch (ServerException e) {
            boolean ok = expectedCode.equals(e.getCode());
            check(name + " [" + e.getCode() + "]", ok);
        }
    }
}
