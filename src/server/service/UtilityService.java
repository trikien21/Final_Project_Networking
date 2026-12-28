package server.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import common.enums.MeterStatus;
import common.enums.UtilityType;
import common.model.UtilityMeter;
import common.model.Contract;
import common.model.UtilityRate;
import common.model.UtilityReading;
import server.dao.ContractDao;
import server.dao.RoomDao;
import server.dao.UtilityMeterDao;
import server.dao.UtilityRateDao;
import server.dao.UtilityReadingDao;
import server.db.DatabaseConnection;
import server.exception.ServerException;
import server.security.SessionInfo;
import server.util.PayloadUtil;

public class UtilityService {
    private final DatabaseConnection db;
    private final UtilityRateDao rateDao;
    private final UtilityMeterDao meterDao;
    private final UtilityReadingDao readingDao;
    private final RoomDao roomDao;
    private final ContractDao contractDao;

    public UtilityService(
            DatabaseConnection db,
            UtilityRateDao rateDao,
            UtilityMeterDao meterDao,
            UtilityReadingDao readingDao,
            RoomDao roomDao,
            ContractDao contractDao) {
        this.db = db;
        this.rateDao = rateDao;
        this.meterDao = meterDao;
        this.readingDao = readingDao;
        this.roomDao = roomDao;
        this.contractDao = contractDao;
    }

    public List<UtilityRate> getRates() {
        return db.execute(rateDao::findAll);
    }

    public UtilityRate addRate(SessionInfo session, Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        UtilityType type = PayloadUtil.getRequiredEnum(map, "utilityType", UtilityType.class, "loai dich vu");
        String unit = PayloadUtil.getRequiredString(map, "unit", "don vi tinh");
        BigDecimal price = PayloadUtil.getRequiredBigDecimal(map, "pricePerUnit", "don gia");
        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw ServerException.validation("Don gia khong duoc am.");
        }
        LocalDate effectiveFrom = PayloadUtil.getRequiredLocalDate(map, "effectiveFrom", "ngay ap dung");

        UtilityRate rate = new UtilityRate();
        rate.setUtilityType(type);
        rate.setUnit(unit);
        rate.setPricePerUnit(price);
        rate.setEffectiveFrom(effectiveFrom);
        rate.setCreatedBy(session.getUserId());

        return db.executeInTransaction(conn -> {
            if (rateDao.existsByTypeAndEffectiveFrom(conn, type, effectiveFrom)) {
                throw ServerException.conflict(
                        "Da ton tai don gia cho loai " + type + " vao ngay ap dung " + effectiveFrom + ".");
            }
            Long id = rateDao.insert(conn, rate);
            return rateDao.findById(conn, id);
        });
    }

    public List<UtilityMeter> getMeters() {
        return db.execute(meterDao::findAll);
    }

    public UtilityMeter addMeter(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long roomId = PayloadUtil.getRequiredLong(map, "roomId", "ID phong");
        UtilityType type = PayloadUtil.getRequiredEnum(map, "utilityType", UtilityType.class, "loai dich vu");
        String meterNumber = PayloadUtil.getRequiredString(map, "meterNumber", "so seri dong ho");
        LocalDate installedAt = PayloadUtil.getRequiredLocalDate(map, "installedAt", "ngay lap dat");
        LocalDate removedAt = PayloadUtil.getLocalDate(map, "removedAt");
        if (removedAt != null && removedAt.isBefore(installedAt)) {
            throw ServerException.validation("Ngay thao dong ho khong duoc truoc ngay lap dat.");
        }
        MeterStatus status = PayloadUtil.getEnum(map, "status", MeterStatus.class, MeterStatus.ACTIVE);

        UtilityMeter meter = new UtilityMeter();
        meter.setRoomId(roomId);
        meter.setUtilityType(type);
        meter.setMeterNumber(meterNumber);
        meter.setInstalledAt(installedAt);
        meter.setRemovedAt(removedAt);
        meter.setStatus(status);

        return db.executeInTransaction(conn -> {
            if (roomDao.findById(conn, roomId) == null) {
                throw ServerException.validation("Phong ID = " + roomId + " khong ton tai.");
            }
            if (meterDao.existsByMeterNumber(conn, meterNumber)) {
                throw ServerException.conflict("So seri dong ho " + meterNumber + " da ton tai.");
            }
            Long id = meterDao.insert(conn, meter);
            return meterDao.findById(conn, id);
        });
    }

    public List<UtilityReading> getReadings() {
        return db.execute(readingDao::findAll);
    }

    public UtilityReading recordReading(SessionInfo session, Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long meterId = PayloadUtil.getRequiredLong(map, "meterId", "ID dong ho");
        Long contractId = PayloadUtil.getRequiredLong(map, "contractId", "ID hop dong");
        Long rateId = PayloadUtil.getRequiredLong(map, "rateId", "ID don gia");
        LocalDate billingMonth = PayloadUtil.getRequiredLocalDate(map, "billingMonth", "ky hoa don");
        if (billingMonth.getDayOfMonth() != 1) {
            throw ServerException.validation("Ky hoa don (billingMonth) phai la ngay dau thang (yyyy-MM-01).");
        }
        LocalDate readingDate = PayloadUtil.getRequiredLocalDate(map, "readingDate", "ngay ghi chi so");
        BigDecimal prev = PayloadUtil.getRequiredBigDecimal(map, "previousReading", "chi so cu");
        BigDecimal curr = PayloadUtil.getRequiredBigDecimal(map, "currentReading", "chi so moi");
        if (prev.compareTo(BigDecimal.ZERO) < 0) {
            throw ServerException.validation("Chi so cu khong duoc am.");
        }
        if (curr.compareTo(prev) < 0) {
            throw ServerException.validation("Chi so moi khong duoc nho hon chi so cu (DB-04).");
        }
        BigDecimal unitPriceInput = PayloadUtil.getBigDecimal(map, "unitPrice");
        if (unitPriceInput != null && unitPriceInput.compareTo(BigDecimal.ZERO) < 0) {
            throw ServerException.validation("Don gia khong duoc am.");
        }

        return db.executeInTransaction(conn -> {
            UtilityMeter meter = meterDao.findById(conn, meterId);
            if (meter == null) {
                throw ServerException.validation("Dong ho ID = " + meterId + " khong ton tai.");
            }
            Contract contract = contractDao.findById(conn, contractId, true);
            if (contract == null) {
                throw ServerException.validation("Hop dong ID = " + contractId + " khong ton tai.");
            }
            UtilityRate rate = rateDao.findById(conn, rateId);
            if (rate == null) {
                throw ServerException.validation("Don gia ID = " + rateId + " khong ton tai.");
            }
            if (!meter.getRoomId().equals(contract.getRoomId())) {
                throw ServerException.validation("Đồng hồ và hợp đồng phải cùng phòng.");
            }
            if (rate.getUtilityType() != meter.getUtilityType()) {
                throw ServerException.validation("Đơn giá không đúng loại đồng hồ điện/nước.");
            }
            if (readingDao.existsByMeterAndBillingMonth(conn, meterId, billingMonth)) {
                throw ServerException.conflict(
                        "Dong ho nay da duoc ghi chi so cho ky " + billingMonth + " (DB-05).");
            }

            BigDecimal unitPrice = rate.getPricePerUnit();
            if (unitPriceInput != null && unitPriceInput.compareTo(unitPrice) != 0) {
                throw ServerException.validation("Đơn giá không khớp với bảng giá. Hãy tải lại và chọn đúng giá.");
            }
            BigDecimal consumption = curr.subtract(prev).setScale(2, RoundingMode.HALF_UP);
            BigDecimal amount = consumption.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);

            UtilityReading reading = new UtilityReading();
            reading.setMeterId(meterId);
            reading.setContractId(contractId);
            reading.setRateId(rateId);
            reading.setBillingMonth(billingMonth);
            reading.setReadingDate(readingDate);
            reading.setPreviousReading(prev);
            reading.setCurrentReading(curr);
            reading.setConsumption(consumption);
            reading.setUnitPrice(unitPrice);
            reading.setAmount(amount);
            reading.setRecordedBy(session.getUserId());

            Long id = readingDao.insert(conn, reading);
            return readingDao.findById(conn, id);
        });
    }
}
