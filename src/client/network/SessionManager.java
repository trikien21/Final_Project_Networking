package client.network;

// Các màn hình dùng chung phiên đăng nhập. Đăng xuất thì xóa thông tin này.
public class SessionManager {
    private static final SessionManager INSTANCE = new SessionManager();
    private String token;
    private String username;

    private SessionManager() {
    }

    public static SessionManager getInstance() {
        return INSTANCE;
    }

    public void setSession(String token, String username) {
        this.token = token;
        this.username = username;
    }

    public void clear() {
        token = null;
        username = null;
    }

    public String getToken() {
        return token;
    }

    public String getUsername() {
        return username;
    }
}
