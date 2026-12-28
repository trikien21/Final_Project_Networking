package server.service;

import java.util.List;
import java.util.Map;

import common.enums.UserRole;
import common.enums.UserStatus;
import common.model.User;
import server.dao.TenantDao;
import server.dao.UserDao;
import server.db.DatabaseConnection;
import server.exception.ServerException;
import server.security.PasswordUtil;
import server.security.SessionInfo;
import server.security.TokenManager;
import server.util.PayloadUtil;

public class UserService {
    private final DatabaseConnection db;
    private final UserDao userDao;
    private final TenantDao tenantDao;
    private final TokenManager tokenManager;

    public UserService(
            DatabaseConnection db,
            UserDao userDao,
            TenantDao tenantDao,
            TokenManager tokenManager) {
        this.db = db;
        this.userDao = userDao;
        this.tenantDao = tenantDao;
        this.tokenManager = tokenManager;
    }

    public List<User> getAllUsers() {
        return db.execute(userDao::findAll);
    }

    public User createUser(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        String username = PayloadUtil.getRequiredString(map, "username", "ten dang nhap");
        if (username.length() < 3) {
            throw ServerException.validation("Ten dang nhap phai co it nhat 3 ky tu.");
        }
        String password = PayloadUtil.getRawString(map, "password");
        if (password == null || password.length() < 6) {
            throw ServerException.validation("Mat khau phai co it nhat 6 ky tu.");
        }
        UserRole role = PayloadUtil.getRequiredEnum(map, "role", UserRole.class, "vai tro");
        Long tenantId = PayloadUtil.getLong(map, "tenantId");
        UserStatus status = PayloadUtil.getEnum(map, "status", UserStatus.class, UserStatus.ACTIVE);

        // DB-01: ADMIN -> tenantId == null; TENANT -> tenantId != null
        if (role == UserRole.ADMIN && tenantId != null) {
            throw ServerException.validation("Tai khoan ADMIN khong duoc gan Tenant ID (DB-01).");
        }
        if (role == UserRole.TENANT && (tenantId == null || tenantId <= 0)) {
            throw ServerException.validation("Tai khoan TENANT bat buoc phai co Tenant ID > 0 (DB-01).");
        }

        String passwordHash = PasswordUtil.hash(password);
        User user = new User();
        user.setUsername(username);
        user.setRole(role);
        user.setTenantId(tenantId);
        user.setStatus(status);

        return db.executeInTransaction(conn -> {
            if (userDao.existsByUsername(conn, username)) {
                throw ServerException.conflict("Ten dang nhap " + username + " da ton tai.");
            }
            if (role == UserRole.TENANT) {
                if (tenantDao.findById(conn, tenantId) == null) {
                    throw ServerException.validation("Nguoi thue ID = " + tenantId + " khong ton tai.");
                }
                if (userDao.existsByTenantId(conn, tenantId)) {
                    throw ServerException.conflict("Nguoi thue ID = " + tenantId + " da co tai khoan lien ket.");
                }
            }
            Long id = userDao.insert(conn, user, passwordHash);
            return userDao.findById(conn, id);
        });
    }

    public User updateUserStatus(SessionInfo session, Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long userId = PayloadUtil.getRequiredLong(map, "userId", "ID tai khoan");
        UserStatus status = PayloadUtil.getRequiredEnum(map, "status", UserStatus.class, "trang thai tai khoan");

        if (session.getUserId().equals(userId) && status != UserStatus.ACTIVE) {
            throw ServerException.validation("Khong the tu khoa hoac vo hieu hoa tai khoan dang dang nhap.");
        }

        User updated = db.executeInTransaction(conn -> {
            User existing = userDao.findById(conn, userId);
            if (existing == null) {
                throw ServerException.notFound("Khong tim thay tai khoan ID = " + userId + ".");
            }
            userDao.updateStatus(conn, userId, status);
            return userDao.findById(conn, userId);
        });

        if (status != UserStatus.ACTIVE) {
            tokenManager.invalidateByUserId(userId);
        }
        return updated;
    }

    public void resetPassword(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long userId = PayloadUtil.getRequiredLong(map, "userId", "ID tai khoan");
        String newPassword = PayloadUtil.getRawString(map, "newPassword");
        if (newPassword == null || newPassword.length() < 6) {
            throw ServerException.validation("Mat khau moi phai co it nhat 6 ky tu.");
        }
        String newHash = PasswordUtil.hash(newPassword);

        db.executeInTransaction(conn -> {
            if (userDao.findById(conn, userId) == null) {
                throw ServerException.notFound("Khong tim thay tai khoan ID = " + userId + ".");
            }
            userDao.updatePasswordHash(conn, userId, newHash);
            return null;
        });
        tokenManager.invalidateByUserId(userId);
    }
}
