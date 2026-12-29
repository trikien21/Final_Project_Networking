package server.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import common.enums.InvoiceItemType;
import common.enums.InvoiceStatus;
import common.enums.NotificationStatus;
import common.enums.NotificationType;
import common.enums.UserRole;
import common.model.Invoice;
import common.model.InvoiceDetail;
import common.model.Notification;
import server.dao.ContractDao;
import server.dao.InvoiceDao;
import server.dao.InvoiceDetailDao;
import server.dao.NotificationDao;
import server.db.DatabaseConnection;
import server.exception.ServerException;
import server.security.SessionInfo;
import server.util.PayloadUtil;

public class InvoiceService {
    private final DatabaseConnection db;
    private final InvoiceDao invoiceDao;
    private final InvoiceDetailDao invoiceDetailDao;
    private final ContractDao contractDao;
    private final NotificationDao notificationDao;

    public InvoiceService(
            DatabaseConnection db,
            InvoiceDao invoiceDao,
            InvoiceDetailDao invoiceDetailDao,
            ContractDao contractDao,
            NotificationDao notificationDao) {
        this.db = db;
        this.invoiceDao = invoiceDao;
        this.invoiceDetailDao = invoiceDetailDao;
        this.contractDao = contractDao;
        this.notificationDao = notificationDao;
    }

    public List<Invoice> getAllInvoices() {
        return db.execute(invoiceDao::findAll);
    }

    public Invoice getInvoiceDetail(SessionInfo session, Object data) {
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
                    throw ServerException.forbidden("Ban khong co quyen xem hoa don cua nguoi khac.");
                }
            }
            inv.setDetails(invoiceDetailDao.findByInvoiceId(conn, invoiceId));
            return inv;
        });
    }

    public Invoice createInvoice(SessionInfo session, Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        String invoiceCode = PayloadUtil.getRequiredString(map, "invoiceCode", "ma hoa don");
        Long contractId = PayloadUtil.getRequiredLong(map, "contractId", "ID hop dong");
        LocalDate billingMonth = PayloadUtil.getRequiredLocalDate(map, "billingMonth", "ky hoa don");
        if (billingMonth.getDayOfMonth() != 1) {
            throw ServerException.validation("Ky hoa don phai la ngay dau thang (yyyy-MM-01).");
        }
        LocalDate issuedDate = PayloadUtil.getLocalDate(map, "issuedDate");
        LocalDate dueDate = PayloadUtil.getRequiredLocalDate(map, "dueDate", "ngay den han");
        InvoiceStatus status = PayloadUtil.getEnum(map, "status", InvoiceStatus.class, InvoiceStatus.DRAFT);
        if (status != InvoiceStatus.DRAFT && status != InvoiceStatus.ISSUED) {
            throw ServerException.validation("Trang thai khi lap hoa don chi duoc la DRAFT hoac ISSUED.");
        }
        if (status == InvoiceStatus.DRAFT) {
            issuedDate = null;
        } else if (issuedDate == null) {
            issuedDate = LocalDate.now();
        }
        if (issuedDate != null && dueDate.isBefore(issuedDate)) {
            throw ServerException.validation("Ngay den han khong duoc truoc ngay phat hanh.");
        }
        String notes = PayloadUtil.getString(map, "notes");

        List<Map<String, Object>> rawDetails = PayloadUtil.getMapList(map, "details");
        if (rawDetails.isEmpty()) {
            throw ServerException.validation("Hoa don phai co it nhat mot khoan thu.");
        }

        List<InvoiceDetail> details = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (Map<String, Object> dMap : rawDetails) {
            InvoiceItemType itemType = PayloadUtil.getRequiredEnum(
                    dMap, "itemType", InvoiceItemType.class, "loai khoan thu");
            String description = PayloadUtil.getRequiredString(dMap, "description", "mo ta khoan thu");
            BigDecimal quantity = PayloadUtil.getRequiredBigDecimal(dMap, "quantity", "so luong");
            if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
                throw ServerException.validation("So luong trong chi tiet hoa don phai lon hon 0.");
            }
            String unit = PayloadUtil.getString(dMap, "unit");
            BigDecimal unitPrice = PayloadUtil.getRequiredBigDecimal(dMap, "unitPrice", "don gia");
            if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
                throw ServerException.validation("Don gia trong chi tiet hoa don khong duoc am.");
            }
            Long readingId = PayloadUtil.getLong(dMap, "readingId");
            BigDecimal lineTotal = quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
            totalAmount = totalAmount.add(lineTotal);

            InvoiceDetail detail = new InvoiceDetail();
            detail.setItemType(itemType);
            detail.setDescription(description);
            detail.setQuantity(quantity);
            detail.setUnit(unit);
            detail.setUnitPrice(unitPrice);
            detail.setLineTotal(lineTotal);
            detail.setReadingId(readingId);
            details.add(detail);
        }

        if (totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw ServerException.validation("Tong tien hoa don phai lon hon 0.");
        }

        LocalDate finalIssuedDate = issuedDate;
        BigDecimal finalTotalAmount = totalAmount.setScale(2, RoundingMode.HALF_UP);

        return db.executeInTransaction(conn -> {
            if (contractDao.findById(conn, contractId, true) == null) {
                throw ServerException.validation("Hop dong ID = " + contractId + " khong ton tai.");
            }
            if (invoiceDao.existsByInvoiceCode(conn, invoiceCode)) {
                throw ServerException.conflict("Ma hoa don " + invoiceCode + " da ton tai.");
            }
            if (invoiceDao.existsByContractAndBillingMonth(conn, contractId, billingMonth)) {
                throw ServerException.conflict(
                        "Hop dong nay da co hoa don trong ky " + billingMonth + " (DB-06).");
            }

            Invoice inv = new Invoice();
            inv.setInvoiceCode(invoiceCode);
            inv.setContractId(contractId);
            inv.setBillingMonth(billingMonth);
            inv.setIssuedDate(finalIssuedDate);
            inv.setDueDate(dueDate);
            inv.setTotalAmount(finalTotalAmount);
            inv.setStatus(status);
            inv.setNotes(notes);
            inv.setCreatedBy(session.getUserId());

            Long invoiceId = invoiceDao.insert(conn, inv);
            invoiceDetailDao.insertAll(conn, invoiceId, details);

            if (status == InvoiceStatus.ISSUED) {
                notifyInvoiceIssued(conn, invoiceId, contractId, invoiceCode, billingMonth, dueDate);
            }

            Invoice created = invoiceDao.findById(conn, invoiceId);
            created.setDetails(invoiceDetailDao.findByInvoiceId(conn, invoiceId));
            return created;
        });
    }

    public Invoice issueInvoice(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long invoiceId = PayloadUtil.getRequiredLong(map, "invoiceId", "ID hoa don");
        return db.executeInTransaction(conn -> {
            Invoice inv = invoiceDao.findByIdForUpdate(conn, invoiceId);
            if (inv == null) {
                throw ServerException.notFound("Khong tim thay hoa don.");
            }
            if (inv.getStatus() != InvoiceStatus.DRAFT) {
                throw ServerException.validation(
                        "Chi co the phat hanh hoa don o trang thai DRAFT (hien tai: " + inv.getStatus() + ").");
            }
            // Ngày phát hành là ngày xác nhận, có thể khác ngày lập nháp.
            LocalDate issuedDate = LocalDate.now();
            LocalDate dueDate = PayloadUtil.getLocalDate(map, "dueDate");
            if (dueDate == null) dueDate = inv.getDueDate();
            if (dueDate.isBefore(issuedDate)) {
                throw ServerException.validation("Hạn thanh toán đã qua. Hãy sửa hạn trước khi phát hành.");
            }
            invoiceDao.issue(conn, invoiceId, issuedDate, dueDate);
            notifyInvoiceIssued(conn, invoiceId, inv.getContractId(),
                    inv.getInvoiceCode(), inv.getBillingMonth(), dueDate);
            return invoiceDao.findById(conn, invoiceId);
        });
    }

    public Invoice cancelInvoice(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long invoiceId = PayloadUtil.getRequiredLong(map, "invoiceId", "ID hoa don");
        return db.executeInTransaction(conn -> {
            Invoice inv = invoiceDao.findByIdForUpdate(conn, invoiceId);
            if (inv == null) {
                throw ServerException.notFound("Khong tim thay hoa don.");
            }
            if (inv.getStatus() == InvoiceStatus.CANCELLED) {
                throw ServerException.validation("Hoa don nay da bi huy truoc do.");
            }
            if (inv.getPaidAmount() != null && inv.getPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
                throw ServerException.conflict(
                        "Khong the huy hoa don da co giao dich thanh toan (DB-08).");
            }
            invoiceDao.updateStatus(conn, invoiceId, InvoiceStatus.CANCELLED);
            return invoiceDao.findById(conn, invoiceId);
        });
    }

    private void notifyInvoiceIssued(
            Connection conn, Long invoiceId, Long contractId, String invoiceCode, LocalDate billingMonth, LocalDate dueDate)
            throws SQLException {
        Long tenantUserId = invoiceDao.findTenantUserIdByContractId(conn, contractId);
        if (tenantUserId == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        Notification n = new Notification();
        n.setUserId(tenantUserId);
        n.setInvoiceId(invoiceId);
        n.setNotificationType(NotificationType.INVOICE_ISSUED);
        n.setTitle("Hoa don " + invoiceCode + " da phat hanh");
        n.setContent("Hoa don ky " + billingMonth + " da duoc phat hanh. Vui long thanh toan truoc ngay " + dueDate + ".");
        n.setScheduledAt(now);
        n.setSentAt(now);
        n.setStatus(NotificationStatus.SENT);
        notificationDao.insert(conn, n);
    }
}
