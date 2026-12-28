package server.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import server.config.ServerConfig;
import server.exception.ServerException;

public class DatabaseConnection {
    private static final String MYSQL_DRIVER = "com.mysql.cj.jdbc.Driver";

    @FunctionalInterface
    public interface SqlWork<T> {
        T execute(Connection conn) throws SQLException;
    }

    private final String url;
    private final String username;
    private final String password;

    public DatabaseConnection(ServerConfig config) {
        this.url = config.getDbUrl();
        this.username = config.getDbUsername();
        this.password = config.getDbPassword();
        try {
            Class.forName(MYSQL_DRIVER);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(
                    "Khong tim thay MySQL JDBC Driver (" + MYSQL_DRIVER
                            + "). Hay dam bao mysql-connector-j-*.jar nam trong thu muc lib/.", e);
        }
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    public void testConnection() {
        try (Connection conn = getConnection()) {
            if (!conn.isValid(5)) {
                throw new IllegalStateException("Ket noi MySQL khong hop le.");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Khong the ket noi MySQL (" + url + "): " + e.getMessage(), e);
        }
    }

    public <T> T execute(SqlWork<T> work) {
        try (Connection conn = getConnection()) {
            return work.execute(conn);
        } catch (ServerException e) {
            throw e;
        } catch (SQLException e) {
            throw translateSqlException(e);
        }
    }

    public <T> T executeInTransaction(SqlWork<T> work) {
        Connection conn = null;
        try {
            conn = getConnection();
            conn.setAutoCommit(false);
            T result = work.execute(conn);
            conn.commit();
            return result;
        } catch (ServerException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw translateSqlException(e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            closeQuietly(conn);
        }
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
        }
    }

    private void closeQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException ignored) {
            }
            try {
                conn.close();
            } catch (SQLException ignored) {
            }
        }
    }

    public static ServerException translateSqlException(SQLException e) {
        int errorCode = e.getErrorCode();
        String msg = e.getMessage() != null ? e.getMessage() : "Loi co so du lieu.";
        switch (errorCode) {
            case 1062:
                return ServerException.conflict("Du lieu bi trung khoa duy nhat (UNIQUE): " + msg);
            case 1451:
                return ServerException.conflict("Khong the xoa ban ghi vi dang duoc tham chieu boi du lieu khac.");
            case 1452:
                return ServerException.validation("Du lieu lien ket (khoa ngoai) khong ton tai.");
            case 3819:
                return ServerException.validation("Du lieu vi pham rang buoc kiem tra (CHECK): " + msg);
            default:
                return ServerException.internal("Loi co so du lieu: " + msg, e);
        }
    }
}
