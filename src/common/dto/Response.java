package common.dto;

import common.protocol.ProtocolConstants;

public class Response {
    private boolean success;
    private String code;
    private String message;
    private Object data;

    public Response() {
    }

    public Response(boolean success, String code, String message, Object data) {
        this.success = success;
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static Response ok(String message, Object data) {
        return new Response(true, ProtocolConstants.CODE_OK, message, data);
    }

    public static Response error(String code, String message) {
        return new Response(false, code, message, null);
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Object getData() {
        return data;
    }

    public void setData(Object data) {
        this.data = data;
    }
}
