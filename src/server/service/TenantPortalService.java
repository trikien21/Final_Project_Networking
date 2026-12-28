package server.service;

import java.util.List;
import java.util.Map;

import common.enums.UserRole;
import common.model.Contract;
import common.model.Invoice;
import common.model.Payment;
import server.dao.ContractDao;
import server.dao.InvoiceDao;
import server.dao.PaymentDao;
import server.db.DatabaseConnection;
import server.exception.ServerException;
import server.security.SessionInfo;

public class TenantPortalService {
    private final DatabaseConnection db;
    private final ContractDao contractDao;
    private final InvoiceDao invoiceDao;
    private final PaymentDao paymentDao;

    public TenantPortalService(
            DatabaseConnection db,
            ContractDao contractDao,
            InvoiceDao invoiceDao,
            PaymentDao paymentDao) {
        this.db = db;
        this.contractDao = contractDao;
        this.invoiceDao = invoiceDao;
        this.paymentDao = paymentDao;
    }

    public Map<String, Object> getMyProfile(SessionInfo session) {
        Long tenantId = requireTenantId(session);
        Map<String, Object> profile = db.execute(conn -> contractDao.findProfileByTenantId(conn, tenantId));
        if (profile == null) {
            throw ServerException.notFound("Khong tim thay ho so nguoi thue.");
        }
        return profile;
    }

    public List<Contract> getMyContracts(SessionInfo session) {
        Long tenantId = requireTenantId(session);
        return db.execute(conn -> contractDao.findByTenantId(conn, tenantId));
    }

    public List<Invoice> getMyInvoices(SessionInfo session) {
        Long tenantId = requireTenantId(session);
        return db.execute(conn -> invoiceDao.findByTenantId(conn, tenantId));
    }

    public List<Payment> getMyPayments(SessionInfo session) {
        Long tenantId = requireTenantId(session);
        return db.execute(conn -> paymentDao.findByTenantId(conn, tenantId));
    }

    private Long requireTenantId(SessionInfo session) {
        if (session == null || session.getRole() != UserRole.TENANT || session.getTenantId() == null) {
            throw ServerException.forbidden("Chuc nang nay chi danh cho tai khoan nguoi thue (TENANT).");
        }
        return session.getTenantId();
    }
}
