package client.network;

public class SessionManager {
    private static SessionManager instance;

    private String token;
    private Long userId;
    private String username;
    private String role;
    private Long tenantId;

    private SessionManager() {
    }

    public static synchronized SessionManager getInstance() {
        if (instance == null) {
            instance = new SessionManager();
        }
        return instance;
    }

    public void setSession(String token, Long userId, String username, String role, Long tenanId) {
        this.token = token;
        this.userId = userId;
        this.username = username;
        this.role = role;
        this.tenantId = tenanId;
    }

    public void clear() {
        this.token = null;
        this.userId = null;
        this.username = null;
        this.role = null;
        this.tenantId = null;
    }

    public boolean isLoggedIn() {
        return username != null && role != null;
    }

    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }

    public String getToken() {
        return token;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getRole() {
        return role;
    }

    public Long getTenanId() {
        return tenantId;
    }

}
