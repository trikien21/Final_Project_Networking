package server.exception;

import common.protocol.ProtocolConstants;

public class ServerException extends RuntimeException {
    private final String code;

    public ServerException(String code, String message) {
        super(message);
        this.code = code;
    }

    public ServerException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public static ServerException badRequest(String message) {
        return new ServerException(ProtocolConstants.CODE_BAD_REQUEST, message);
    }

    public static ServerException validation(String message) {
        return new ServerException(ProtocolConstants.CODE_VALIDATION_ERROR, message);
    }

    public static ServerException unauthorized(String message) {
        return new ServerException(ProtocolConstants.CODE_UNAUTHORIZED, message);
    }

    public static ServerException forbidden(String message) {
        return new ServerException(ProtocolConstants.CODE_FORBIDDEN, message);
    }

    public static ServerException notFound(String message) {
        return new ServerException(ProtocolConstants.CODE_NOT_FOUND, message);
    }

    public static ServerException conflict(String message) {
        return new ServerException(ProtocolConstants.CODE_CONFLICT, message);
    }

    public static ServerException internal(String message) {
        return new ServerException(ProtocolConstants.CODE_INTERNAL_ERROR, message);
    }

    public static ServerException internal(String message, Throwable cause) {
        return new ServerException(ProtocolConstants.CODE_INTERNAL_ERROR, message, cause);
    }
}
