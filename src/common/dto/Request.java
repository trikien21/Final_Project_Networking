package common.dto;

public class Request {
    private String action;
    private String token;
    private Object data;

    public Request() {
    }

    public Request(String action, Object data) {
        this.action = action;
        this.data = data;
    }

    public Request(String action, String token, Object data) {
        this.action = action;
        this.token = token;
        this.data = data;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public Object getData() {
        return data;
    }

    public void setData(Object data) {
        this.data = data;
    }
}
