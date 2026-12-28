package server.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import common.enums.TenantStatus;
import common.model.Tenant;
import server.dao.TenantDao;
import server.db.DatabaseConnection;
import server.exception.ServerException;
import server.util.PayloadUtil;

public class TenantService {
    private final DatabaseConnection db;
    private final TenantDao tenantDao;

    public TenantService(DatabaseConnection db, TenantDao tenantDao) {
        this.db = db;
        this.tenantDao = tenantDao;
    }

    public List<Tenant> getAllTenants() {
        return db.execute(tenantDao::findAll);
    }

    public Tenant getTenantById(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long tenantId = PayloadUtil.getRequiredLong(map, "tenantId", "ID nguoi thue");
        Tenant tenant = db.execute(conn -> tenantDao.findById(conn, tenantId));
        if (tenant == null) {
            throw ServerException.notFound("Khong tim thay nguoi thue ID = " + tenantId + ".");
        }
        return tenant;
    }

    public List<Tenant> searchTenants(Object data) {
        Map<String, Object> map = PayloadUtil.asMap(data);
        String keyword = PayloadUtil.getString(map, "keyword");
        String statusStr = PayloadUtil.getString(map, "status");
        TenantStatus status = null;
        if (statusStr != null && !"TAT CA".equalsIgnoreCase(statusStr)) {
            status = PayloadUtil.getEnum(map, "status", TenantStatus.class, null);
        }
        TenantStatus finalStatus = status;
        return db.execute(conn -> tenantDao.search(conn, keyword, finalStatus));
    }

    public Tenant addTenant(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Tenant tenant = parseAndValidateTenant(map, null);
        return db.executeInTransaction(conn -> {
            if (tenantDao.existsByNationalId(conn, tenant.getNationalId(), null)) {
                throw ServerException.conflict("So CCCD/CMND " + tenant.getNationalId() + " da ton tai.");
            }
            Long id = tenantDao.insert(conn, tenant);
            return tenantDao.findById(conn, id);
        });
    }

    public Tenant updateTenant(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long tenantId = PayloadUtil.getRequiredLong(map, "tenantId", "ID nguoi thue");
        Tenant tenant = parseAndValidateTenant(map, tenantId);
        return db.executeInTransaction(conn -> {
            Tenant existing = tenantDao.findById(conn, tenantId);
            if (existing == null) {
                throw ServerException.notFound("Khong tim thay nguoi thue can cap nhat.");
            }
            if (tenantDao.existsByNationalId(conn, tenant.getNationalId(), tenantId)) {
                throw ServerException.conflict("So CCCD/CMND " + tenant.getNationalId() + " da ton tai.");
            }
            tenantDao.update(conn, tenant);
            return tenantDao.findById(conn, tenantId);
        });
    }

    public void deleteTenant(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long tenantId = PayloadUtil.getRequiredLong(map, "tenantId", "ID nguoi thue");
        db.executeInTransaction(conn -> {
            Tenant existing = tenantDao.findById(conn, tenantId);
            if (existing == null) {
                throw ServerException.notFound("Khong tim thay nguoi thue can xoa.");
            }
            if (tenantDao.hasDependencies(conn, tenantId)) {
                throw ServerException.conflict(
                        "Khong the xoa nguoi thue vi dang co hop dong hoac tai khoan lien ket (DB-07).");
            }
            tenantDao.delete(conn, tenantId);
            return null;
        });
    }

    private Tenant parseAndValidateTenant(Map<String, Object> map, Long tenantId) {
        String fullName = PayloadUtil.getRequiredString(map, "fullName", "ho ten nguoi thue");
        String nationalId = PayloadUtil.getString(map, "nationalId");
        String phone = PayloadUtil.getRequiredString(map, "phone", "so dien thoai");
        if (!phone.matches("\\d{9,15}")) {
            throw ServerException.validation("So dien thoai phai gom 9 den 15 chu so.");
        }
        String email = PayloadUtil.getString(map, "email");
        if (email != null && !email.contains("@")) {
            throw ServerException.validation("Dia chi email khong hop le.");
        }
        LocalDate dob = PayloadUtil.getLocalDate(map, "dateOfBirth");
        String address = PayloadUtil.getString(map, "address");
        TenantStatus status = PayloadUtil.getEnum(map, "status", TenantStatus.class, TenantStatus.ACTIVE);

        Tenant t = new Tenant();
        t.setTenantId(tenantId);
        t.setFullName(fullName);
        t.setNationalId(nationalId);
        t.setPhone(phone);
        t.setEmail(email);
        t.setDateOfBirth(dob);
        t.setAddress(address);
        t.setStatus(status);
        return t;
    }
}
