package server.service;

import java.util.LinkedHashMap;
import java.util.Map;

import common.enums.UserStatus;
import common.model.User;
import server.dao.UserDao;
import server.dao.UserDao.UserAuthRecord;
import server.db.DatabaseConnection;
import server.exception.ServerException;
import server.security.PasswordUtil;
import server.security.SessionInfo;
import server.security.TokenManager;
import server.util.PayloadUtil;

public class AuthService {
    private final DatabaseConnection db;
    private final UserDao userDao;
    private final TokenManager tokenManager;

    public AuthService(DatabaseConnection db, UserDao userDao, TokenManager tokenManager) {
        this.db = db;
        this.userDao = userDao;
        this.tokenManager = tokenManager;
    }

    public String ping() {
        return "PONG";
    }

    public Map<String, Object> login(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        String username = PayloadUtil.getRequiredString(map, "username", "ten dang nhap");
        String password = PayloadUtil.getRawString(map, "password");
        if (password == null || password.isEmpty()) {
            throw ServerException.validation("Vui long nhap mat khau.");
        }

        UserAuthRecord record = db.execute(conn -> userDao.findByUsernameWithPassword(conn, username));
        if (record == null || !PasswordUtil.verify(password, record.getPasswordHash())) {
            throw ServerException.unauthorized("Ten dang nhap hoac mat khau khong chinh xac.");
        }

        User user = record.getUser();
        if (user.getStatus() == UserStatus.LOCKED) {
            throw ServerException.forbidden("Tai khoan da bi khoa. Vui long lien he quan tri vien.");
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw ServerException.forbidden("Tai khoan khong o trang thai hoat dong.");
        }

        String token = tokenManager.createSession(user);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", token);
        result.put("user", user);
        return result;
    }

    public void logout(SessionInfo session) {
        if (session != null) {
            tokenManager.invalidateToken(session.getToken());
        }
    }

    public User getCurrentUser(SessionInfo session) {
        User user = db.execute(conn -> userDao.findById(conn, session.getUserId()));
        if (user == null) {
            tokenManager.invalidateToken(session.getToken());
            throw ServerException.unauthorized("Tai khoan khong con ton tai.");
        }
        return user;
    }

    public void changePassword(SessionInfo session, Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        String oldPassword = PayloadUtil.getRawString(map, "oldPassword");
        String newPassword = PayloadUtil.getRawString(map, "newPassword");
        if (oldPassword == null || oldPassword.isEmpty()) {
            throw ServerException.validation("Vui long nhap mat khau hien tai.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw ServerException.validation("Mat khau moi phai co it nhat 6 ky tu.");
        }

        db.executeInTransaction(conn -> {
            UserAuthRecord record = userDao.findByIdWithPassword(conn, session.getUserId());
            if (record == null) {
                throw ServerException.notFound("Khong tim thay tai khoan.");
            }
            if (!PasswordUtil.verify(oldPassword, record.getPasswordHash())) {
                throw ServerException.validation("Mat khau hien tai khong chinh xac.");
            }
            String newHash = PasswordUtil.hash(newPassword);
            userDao.updatePasswordHash(conn, session.getUserId(), newHash);
            return null;
        });
    }
}
