package common.protocol;

public final class ProtocolConstants {
    public static final int DEFAULT_PORT = 5050;
    public static final String CHARSET = "UTF-8";
    public static final String LINE_DELIMITER = "\n";

    // Ma trang thai / ma loi chuan
    public static final String CODE_OK = "OK";
    public static final String CODE_BAD_REQUEST = "BAD_REQUEST";
    public static final String CODE_VALIDATION_ERROR = "VALIDATION_ERROR";
    public static final String CODE_UNAUTHORIZED = "UNAUTHORIZED";
    public static final String CODE_FORBIDDEN = "FORBIDDEN";
    public static final String CODE_NOT_FOUND = "NOT_FOUND";
    public static final String CODE_CONFLICT = "CONFLICT";
    public static final String CODE_INTERNAL_ERROR = "INTERNAL_ERROR";

    // He thong & Xac thuc (F01)
    public static final String ACTION_PING = "PING";
    public static final String ACTION_LOGIN = "LOGIN";
    public static final String ACTION_LOGOUT = "LOGOUT";
    public static final String ACTION_GET_CURRENT_USER = "GET_CURRENT_USER";
    public static final String ACTION_CHANGE_PASSWORD = "CHANGE_PASSWORD";

    // Quan ly phong (F02)
    public static final String ACTION_GET_ALL_ROOMS = "GET_ALL_ROOMS";
    public static final String ACTION_GET_ROOM_BY_ID = "GET_ROOM_BY_ID";
    public static final String ACTION_SEARCH_ROOMS = "SEARCH_ROOMS";
    public static final String ACTION_ADD_ROOM = "ADD_ROOM";
    public static final String ACTION_UPDATE_ROOM = "UPDATE_ROOM";
    public static final String ACTION_DELETE_ROOM = "DELETE_ROOM";

    // Quan ly nguoi thue (F03)
    public static final String ACTION_GET_ALL_TENANTS = "GET_ALL_TENANTS";
    public static final String ACTION_GET_TENANT_BY_ID = "GET_TENANT_BY_ID";
    public static final String ACTION_SEARCH_TENANTS = "SEARCH_TENANTS";
    public static final String ACTION_ADD_TENANT = "ADD_TENANT";
    public static final String ACTION_UPDATE_TENANT = "UPDATE_TENANT";
    public static final String ACTION_DELETE_TENANT = "DELETE_TENANT";

    // Quan ly hop dong (F04)
    public static final String ACTION_GET_ALL_CONTRACTS = "GET_ALL_CONTRACTS";
    public static final String ACTION_GET_CONTRACT_BY_ID = "GET_CONTRACT_BY_ID";
    public static final String ACTION_CREATE_CONTRACT = "CREATE_CONTRACT";
    public static final String ACTION_UPDATE_CONTRACT = "UPDATE_CONTRACT";
    public static final String ACTION_ACTIVATE_CONTRACT = "ACTIVATE_CONTRACT";
    public static final String ACTION_END_CONTRACT = "END_CONTRACT";
    public static final String ACTION_TERMINATE_CONTRACT = "TERMINATE_CONTRACT";

    // Quan ly dien nuoc (Utility)
    public static final String ACTION_GET_UTILITY_RATES = "GET_UTILITY_RATES";
    public static final String ACTION_ADD_UTILITY_RATE = "ADD_UTILITY_RATE";
    public static final String ACTION_GET_UTILITY_METERS = "GET_UTILITY_METERS";
    public static final String ACTION_ADD_UTILITY_METER = "ADD_UTILITY_METER";
    public static final String ACTION_GET_UTILITY_READINGS = "GET_UTILITY_READINGS";
    public static final String ACTION_RECORD_UTILITY_READING = "RECORD_UTILITY_READING";

    // Quan ly hoa don (F05)
    public static final String ACTION_GET_ALL_INVOICES = "GET_ALL_INVOICES";
    public static final String ACTION_GET_INVOICE_DETAIL = "GET_INVOICE_DETAIL";
    public static final String ACTION_CREATE_INVOICE = "CREATE_INVOICE";
    public static final String ACTION_ISSUE_INVOICE = "ISSUE_INVOICE";
    public static final String ACTION_CANCEL_INVOICE = "CANCEL_INVOICE";

    // Quan ly thanh toan (F06)
    public static final String ACTION_GET_ALL_PAYMENTS = "GET_ALL_PAYMENTS";
    public static final String ACTION_GET_PAYMENTS_BY_INVOICE = "GET_PAYMENTS_BY_INVOICE";
    public static final String ACTION_RECORD_PAYMENT = "RECORD_PAYMENT";
    public static final String ACTION_VOID_PAYMENT = "VOID_PAYMENT";

    // Quan ly tai khoan (F07)
    public static final String ACTION_GET_ALL_USERS = "GET_ALL_USERS";
    public static final String ACTION_CREATE_USER = "CREATE_USER";
    public static final String ACTION_UPDATE_USER_STATUS = "UPDATE_USER_STATUS";
    public static final String ACTION_RESET_PASSWORD = "RESET_PASSWORD";

    // Thong ke (F08)
    public static final String ACTION_GET_DASHBOARD_SUMMARY = "GET_DASHBOARD_SUMMARY";
    public static final String ACTION_GET_OVERDUE_INVOICES = "GET_OVERDUE_INVOICES";

    // Thong bao
    public static final String ACTION_GET_ALL_NOTIFICATIONS = "GET_ALL_NOTIFICATIONS";
    public static final String ACTION_GET_MY_NOTIFICATIONS = "GET_MY_NOTIFICATIONS";
    public static final String ACTION_CREATE_NOTIFICATION = "CREATE_NOTIFICATION";
    public static final String ACTION_MARK_NOTIFICATION_READ = "MARK_NOTIFICATION_READ";

    // Cong nguoi thue (F09)
    public static final String ACTION_GET_MY_PROFILE = "GET_MY_PROFILE";
    public static final String ACTION_GET_MY_CONTRACTS = "GET_MY_CONTRACTS";
    public static final String ACTION_GET_MY_INVOICES = "GET_MY_INVOICES";
    public static final String ACTION_GET_MY_PAYMENTS = "GET_MY_PAYMENTS";

    private ProtocolConstants() {
    }
}
