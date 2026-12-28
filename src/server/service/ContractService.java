package server.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import common.enums.ContractStatus;
import common.enums.RoomStatus;
import common.model.Contract;
import server.dao.ContractDao;
import server.dao.RoomDao;
import server.dao.TenantDao;
import server.db.DatabaseConnection;
import server.exception.ServerException;
import server.security.SessionInfo;
import server.util.PayloadUtil;

public class ContractService {
    private final DatabaseConnection db;
    private final ContractDao contractDao;
    private final RoomDao roomDao;
    private final TenantDao tenantDao;

    public ContractService(DatabaseConnection db, ContractDao contractDao, RoomDao roomDao, TenantDao tenantDao) {
        this.db = db;
        this.contractDao = contractDao;
        this.roomDao = roomDao;
        this.tenantDao = tenantDao;
    }

    public List<Contract> getAllContracts() {
        return db.execute(contractDao::findAll);
    }

    public Contract getContractById(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long contractId = PayloadUtil.getRequiredLong(map, "contractId", "ID hop dong");
        Contract c = db.execute(conn -> contractDao.findById(conn, contractId));
        if (c == null) {
            throw ServerException.notFound("Khong tim thay hop dong ID = " + contractId + ".");
        }
        return c;
    }

    public Contract createContract(SessionInfo session, Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Contract contract = parseAndValidateContract(map, null);
        contract.setCreatedBy(session.getUserId());

        return db.executeInTransaction(conn -> {
            if (roomDao.findById(conn, contract.getRoomId()) == null) {
                throw ServerException.validation("Phong ID = " + contract.getRoomId() + " khong ton tai.");
            }
            if (tenantDao.findById(conn, contract.getTenantId()) == null) {
                throw ServerException.validation("Nguoi thue ID = " + contract.getTenantId() + " khong ton tai.");
            }
            if (contractDao.existsByContractCode(conn, contract.getContractCode(), null)) {
                throw ServerException.conflict("Ma hop dong " + contract.getContractCode() + " da ton tai.");
            }
            if (contract.getStatus() == ContractStatus.ACTIVE) {
                if (contractDao.hasOverlappingActiveContract(
                        conn, contract.getRoomId(), contract.getStartDate(), contract.getEndDate(), null)) {
                    throw ServerException.conflict(
                            "Phong nay da co hop dong ACTIVE trung khoang thoi gian (DB-03).");
                }
            }
            Long id = contractDao.insert(conn, contract);
            if (contract.getStatus() == ContractStatus.ACTIVE) {
                roomDao.updateStatus(conn, contract.getRoomId(), RoomStatus.OCCUPIED);
            }
            return contractDao.findById(conn, id);
        });
    }

    public Contract updateContract(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long contractId = PayloadUtil.getRequiredLong(map, "contractId", "ID hop dong");
        Contract contract = parseAndValidateContract(map, contractId);

        return db.executeInTransaction(conn -> {
            Contract existing = contractDao.findById(conn, contractId, true);
            if (existing == null) {
                throw ServerException.notFound("Khong tim thay hop dong can cap nhat.");
            }
            boolean changed = !existing.getTenantId().equals(contract.getTenantId())
                    || !existing.getRoomId().equals(contract.getRoomId());
            if (changed && contractDao.hasHistory(conn, contractId)) {
                throw ServerException.conflict("Hợp đồng đã có hóa đơn hoặc chỉ số điện nước. "
                        + "Hãy lập hợp đồng mới để đổi người thuê hoặc phòng.");
            }
            if (roomDao.findById(conn, contract.getRoomId()) == null) {
                throw ServerException.validation("Phong ID = " + contract.getRoomId() + " khong ton tai.");
            }
            if (tenantDao.findById(conn, contract.getTenantId()) == null) {
                throw ServerException.validation("Nguoi thue ID = " + contract.getTenantId() + " khong ton tai.");
            }
            if (contractDao.existsByContractCode(conn, contract.getContractCode(), contractId)) {
                throw ServerException.conflict("Ma hop dong " + contract.getContractCode() + " da ton tai.");
            }
            if (contract.getStatus() == ContractStatus.ACTIVE) {
                if (contractDao.hasOverlappingActiveContract(
                        conn, contract.getRoomId(), contract.getStartDate(), contract.getEndDate(), contractId)) {
                    throw ServerException.conflict(
                            "Phong nay da co hop dong ACTIVE trung khoang thoi gian (DB-03).");
                }
            }
            contractDao.update(conn, contract);

            if (contract.getStatus() == ContractStatus.ACTIVE) {
                roomDao.updateStatus(conn, contract.getRoomId(), RoomStatus.OCCUPIED);
            }
            if (!existing.getRoomId().equals(contract.getRoomId())
                    && contractDao.countActiveContractsByRoom(conn, existing.getRoomId(), contractId) == 0) {
                roomDao.updateStatus(conn, existing.getRoomId(), RoomStatus.AVAILABLE);
            } else if (existing.getStatus() == ContractStatus.ACTIVE
                    && contract.getStatus() != ContractStatus.ACTIVE
                    && contractDao.countActiveContractsByRoom(conn, contract.getRoomId(), contractId) == 0) {
                roomDao.updateStatus(conn, contract.getRoomId(), RoomStatus.AVAILABLE);
            }

            return contractDao.findById(conn, contractId);
        });
    }

    public Contract activateContract(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long contractId = PayloadUtil.getRequiredLong(map, "contractId", "ID hop dong");
        return db.executeInTransaction(conn -> {
            Contract existing = contractDao.findById(conn, contractId);
            if (existing == null) {
                throw ServerException.notFound("Khong tim thay hop dong.");
            }
            if (existing.getStatus() != ContractStatus.DRAFT) {
                throw ServerException.validation(
                        "Chi co the kich hoat hop dong o trang thai DRAFT (hien tai: " + existing.getStatus() + ").");
            }
            if (contractDao.hasOverlappingActiveContract(
                    conn, existing.getRoomId(), existing.getStartDate(), existing.getEndDate(), contractId)) {
                throw ServerException.conflict(
                        "Phong nay da co hop dong ACTIVE trung khoang thoi gian (DB-03).");
            }
            contractDao.updateStatus(conn, contractId, ContractStatus.ACTIVE);
            roomDao.updateStatus(conn, existing.getRoomId(), RoomStatus.OCCUPIED);
            return contractDao.findById(conn, contractId);
        });
    }

    public Contract endContract(Object data) {
        return closeContract(data, ContractStatus.ENDED);
    }

    public Contract terminateContract(Object data) {
        return closeContract(data, ContractStatus.TERMINATED);
    }

    private Contract closeContract(Object data, ContractStatus targetStatus) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long contractId = PayloadUtil.getRequiredLong(map, "contractId", "ID hop dong");
        return db.executeInTransaction(conn -> {
            Contract existing = contractDao.findById(conn, contractId);
            if (existing == null) {
                throw ServerException.notFound("Khong tim thay hop dong.");
            }
            if (existing.getStatus() != ContractStatus.ACTIVE) {
                throw ServerException.validation(
                        "Chi co the " + (targetStatus == ContractStatus.ENDED ? "ket thuc" : "cham dut")
                                + " hop dong dang o trang thai ACTIVE (hien tai: " + existing.getStatus() + ").");
            }
            contractDao.updateStatus(conn, contractId, targetStatus);
            if (contractDao.countActiveContractsByRoom(conn, existing.getRoomId(), contractId) == 0) {
                roomDao.updateStatus(conn, existing.getRoomId(), RoomStatus.AVAILABLE);
            }
            return contractDao.findById(conn, contractId);
        });
    }

    private Contract parseAndValidateContract(Map<String, Object> map, Long contractId) {
        String code = PayloadUtil.getRequiredString(map, "contractCode", "ma hop dong");
        Long roomId = PayloadUtil.getRequiredLong(map, "roomId", "ID phong");
        Long tenantId = PayloadUtil.getRequiredLong(map, "tenantId", "ID nguoi thue");
        LocalDate startDate = PayloadUtil.getRequiredLocalDate(map, "startDate", "ngay bat dau");
        LocalDate endDate = PayloadUtil.getRequiredLocalDate(map, "endDate", "ngay ket thuc");
        if (endDate.isBefore(startDate)) {
            throw ServerException.validation("Ngay ket thuc khong duoc truoc ngay bat dau (DB-02).");
        }
        BigDecimal monthlyRent = PayloadUtil.getRequiredBigDecimal(map, "monthlyRent", "gia thue hang thang");
        if (monthlyRent.compareTo(BigDecimal.ZERO) < 0) {
            throw ServerException.validation("Gia thue hang thang khong duoc am.");
        }
        BigDecimal deposit = PayloadUtil.getBigDecimal(map, "depositAmount");
        if (deposit == null) {
            deposit = BigDecimal.ZERO;
        }
        if (deposit.compareTo(BigDecimal.ZERO) < 0) {
            throw ServerException.validation("Tien dat coc khong duoc am.");
        }
        Integer dueDay = PayloadUtil.getInteger(map, "paymentDueDay");
        if (dueDay == null) {
            dueDay = 5;
        }
        if (dueDay < 1 || dueDay > 28) {
            throw ServerException.validation("Ngay den han hang thang phai tu 1 den 28.");
        }
        ContractStatus status = PayloadUtil.getEnum(map, "status", ContractStatus.class, ContractStatus.DRAFT);
        String terms = PayloadUtil.getString(map, "terms");

        Contract c = new Contract();
        c.setContractId(contractId);
        c.setContractCode(code);
        c.setRoomId(roomId);
        c.setTenantId(tenantId);
        c.setStartDate(startDate);
        c.setEndDate(endDate);
        c.setMonthlyRent(monthlyRent);
        c.setDepositAmount(deposit);
        c.setPaymentDueDay(dueDay);
        c.setStatus(status);
        c.setTerms(terms);
        return c;
    }
}
