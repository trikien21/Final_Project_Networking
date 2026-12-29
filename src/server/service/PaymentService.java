package server.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import common.enums.InvoiceStatus;
import common.enums.NotificationStatus;
import common.enums.NotificationType;
import common.enums.PaymentMethod;
import common.enums.PaymentStatus;
import common.enums.UserRole;
import common.model.Invoice;
import common.model.Notification;
import common.model.Payment;
import server.dao.InvoiceDao;
import server.dao.NotificationDao;
import server.dao.PaymentDao;
import server.db.DatabaseConnection;
import server.exception.ServerException;
import server.security.SessionInfo;
import server.util.PayloadUtil;

public class PaymentService {
    private final DatabaseConnection db;
    private final PaymentDao paymentDao;
    private final InvoiceDao invoiceDao;
    private final NotificationDao notificationDao;

    public PaymentService(
            DatabaseConnection db,
            PaymentDao paymentDao,
            InvoiceDao invoiceDao,
            NotificationDao notificationDao) {
        this.db = db;
        this.paymentDao = paymentDao;
        this.invoiceDao = invoiceDao;
        this.notificationDao = notificationDao;
    }

    public List<Payment> getAllPayments() {
        return db.execute(paymentDao::findAll);
    }

    public List<Payment> getPaymentsByInvoice(SessionInfo session, Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long invoiceId = PayloadUtil.getRequiredLong(map, "invoiceId", "ID hoa don");
        return db.execute(conn -> {
            Invoice inv = invoiceDao.findById(conn, invoiceId);
            if (inv == null) {
                throw ServerException.notFound("Khong tim thay hoa don ID = " + invoiceId + ".");
            }
            if (session.getRole() == UserRole.TENANT) {
                Long ownerTenantId = invoiceDao.findTenantIdByInvoiceId(conn, invoiceId);
                if (ownerTenantId == null || !ownerTenantId.equals(session.getTenantId())) {
                    throw ServerException.forbidden("Ban khong co quyen xem thanh toan cua nguoi khac.");
                }
            }
            return paymentDao.findByInvoiceId(conn, invoiceId);
        });
    }

    public Payment recordPayment(SessionInfo session, Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        String paymentCode = PayloadUtil.getRequiredString(map, "paymentCode", "ma giao dich");
        Long invoiceId = PayloadUtil.getRequiredLong(map, "invoiceId", "ID hoa don");
        BigDecimal amount = PayloadUtil.getRequiredBigDecimal(map, "amount", "so tien thanh toan");
        if (amount.stripTrailingZeros().scale() > 2) {
            throw ServerException.validation("Số tiền thu chỉ được có tối đa 2 chữ số thập phân.");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw ServerException.validation("So tien thanh toan phai lon hon 0.");
        }
        PaymentMethod method = PayloadUtil.getRequiredEnum(
                map, "paymentMethod", PaymentMethod.class, "phuong thuc thanh toan");
        String transactionRef = PayloadUtil.getString(map, "transactionReference");
        LocalDateTime paymentDate = PayloadUtil.getLocalDateTime(map, "paymentDate");
        if (paymentDate == null) {
            paymentDate = LocalDateTime.now();
        }
        String note = PayloadUtil.getString(map, "note");
        LocalDateTime finalPaymentDate = paymentDate;

        return db.executeInTransaction(conn -> {
            // Khoa dong hoa don TRUOC moi cau SELECT de tranh stale MVCC snapshot (REPEATABLE READ)
            // Khóa hóa đơn trong giao dịch để hai máy không cùng thu vượt số tiền còn nợ.
            Invoice inv = invoiceDao.findByIdForUpdate(conn, invoiceId);
            if (inv == null) {
                throw ServerException.notFound("Khong tim thay hoa don ID = " + invoiceId + ".");
            }
            if (paymentDao.existsByPaymentCode(conn, paymentCode)) {
                throw ServerException.conflict("Ma giao dich " + paymentCode + " da ton tai.");
            }
            if (inv.getStatus() == InvoiceStatus.CANCELLED) {
                throw ServerException.validation("Hoa don da bi huy, khong the ghi nhan thanh toan.");
            }
            if (inv.getStatus() == InvoiceStatus.DRAFT) {
                throw ServerException.validation("Hoa don o trang thai DRAFT chua duoc phat hanh, khong the thanh toan.");
            }
            if (inv.getStatus() == InvoiceStatus.PAID) {
                throw ServerException.validation("Hoa don da duoc thanh toan day du.");
            }

            BigDecimal paidSoFar = paymentDao.sumCompletedByInvoiceIdForUpdate(conn, invoiceId);
            BigDecimal remaining = inv.getTotalAmount().subtract(paidSoFar);
            if (amount.compareTo(remaining) > 0) {
                throw ServerException.validation(
                        "So tien thanh toan (" + amount + ") vuot qua so du con lai (" + remaining + ") (DB-09).");
            }

            Payment payment = new Payment();
            payment.setPaymentCode(paymentCode);
            payment.setInvoiceId(invoiceId);
            payment.setAmount(amount);
            payment.setPaymentMethod(method);
            payment.setTransactionReference(transactionRef);
            payment.setPaymentDate(finalPaymentDate);
            payment.setStatus(PaymentStatus.COMPLETED);
            payment.setReceivedBy(session.getUserId());
            payment.setNote(note);

            Long paymentId = paymentDao.insert(conn, payment);

            BigDecimal newPaid = paidSoFar.add(amount);
            InvoiceStatus newStatus = newPaid.compareTo(inv.getTotalAmount()) >= 0
                    ? InvoiceStatus.PAID
                    : InvoiceStatus.PARTIALLY_PAID;
            invoiceDao.updateStatus(conn, invoiceId, newStatus);

            notifyPaymentReceived(conn, invoiceId, inv.getInvoiceCode(), paymentCode, amount, newStatus);
            return paymentDao.findById(conn, paymentId);
        });
    }

    public Payment voidPayment(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long paymentId = PayloadUtil.getRequiredLong(map, "paymentId", "ID giao dich thanh toan");

        return db.executeInTransaction(conn -> {
            Payment payment = paymentDao.findById(conn, paymentId);
            if (payment == null) {
                throw ServerException.notFound("Khong tim thay giao dich thanh toan.");
            }
            if (payment.getStatus() == PaymentStatus.VOIDED) {
                throw ServerException.conflict("Giao dich nay da bi huy truoc do.");
            }

            Invoice inv = invoiceDao.findByIdForUpdate(conn, payment.getInvoiceId());
            if (inv == null) {
                throw ServerException.notFound("Khong tim thay hoa don lien quan.");
            }

            paymentDao.updateStatus(conn, paymentId, PaymentStatus.VOIDED);

            if (inv.getStatus() != InvoiceStatus.CANCELLED) {
                BigDecimal newPaid = paymentDao.sumCompletedByInvoiceIdForUpdate(conn, inv.getInvoiceId());
                InvoiceStatus newStatus;
                if (newPaid.compareTo(BigDecimal.ZERO) <= 0) {
                    newStatus = InvoiceStatus.ISSUED;
                } else if (newPaid.compareTo(inv.getTotalAmount()) >= 0) {
                    newStatus = InvoiceStatus.PAID;
                } else {
                    newStatus = InvoiceStatus.PARTIALLY_PAID;
                }
                invoiceDao.updateStatus(conn, inv.getInvoiceId(), newStatus);
            }

            return paymentDao.findById(conn, paymentId);
        });
    }

    private void notifyPaymentReceived(
            Connection conn,
            Long invoiceId,
            String invoiceCode,
            String paymentCode,
            BigDecimal amount,
            InvoiceStatus newStatus) throws SQLException {
        Long tenantUserId = invoiceDao.findTenantUserIdByInvoiceId(conn, invoiceId);
        if (tenantUserId == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        Notification n = new Notification();
        n.setUserId(tenantUserId);
        n.setInvoiceId(invoiceId);
        n.setNotificationType(NotificationType.PAYMENT_RECEIVED);
        n.setTitle("Da nhan thanh toan cho hoa don " + invoiceCode);
        n.setContent("He thong da ghi nhan giao dich " + paymentCode + " voi so tien " + amount
                + " VND. Trang thai hoa don hien tai: " + newStatus + ".");
        n.setScheduledAt(now);
        n.setSentAt(now);
        n.setStatus(NotificationStatus.SENT);
        notificationDao.insert(conn, n);
    }
}
