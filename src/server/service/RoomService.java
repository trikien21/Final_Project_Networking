package server.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import common.enums.RoomStatus;
import common.model.Room;
import server.dao.RoomDao;
import server.db.DatabaseConnection;
import server.exception.ServerException;
import server.util.PayloadUtil;

public class RoomService {
    private final DatabaseConnection db;
    private final RoomDao roomDao;

    public RoomService(DatabaseConnection db, RoomDao roomDao) {
        this.db = db;
        this.roomDao = roomDao;
    }

    public List<Room> getAllRooms() {
        return db.execute(roomDao::findAll);
    }

    public Room getRoomById(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long roomId = PayloadUtil.getRequiredLong(map, "roomId", "ID phong");
        Room room = db.execute(conn -> roomDao.findById(conn, roomId));
        if (room == null) {
            throw ServerException.notFound("Khong tim thay phong ID = " + roomId + ".");
        }
        return room;
    }

    public List<Room> searchRooms(Object data) {
        Map<String, Object> map = PayloadUtil.asMap(data);
        String keyword = PayloadUtil.getString(map, "keyword");
        String statusStr = PayloadUtil.getString(map, "status");
        RoomStatus status = null;
        if (statusStr != null && !"TAT CA".equalsIgnoreCase(statusStr)) {
            status = PayloadUtil.getEnum(map, "status", RoomStatus.class, null);
        }
        RoomStatus finalStatus = status;
        return db.execute(conn -> roomDao.search(conn, keyword, finalStatus));
    }

    public Room addRoom(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Room room = parseAndValidateRoom(map, null);
        return db.executeInTransaction(conn -> {
            if (roomDao.existsByRoomCode(conn, room.getRoomCode(), null)) {
                throw ServerException.conflict("Ma phong " + room.getRoomCode() + " da ton tai.");
            }
            Long id = roomDao.insert(conn, room);
            return roomDao.findById(conn, id);
        });
    }

    public Room updateRoom(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long roomId = PayloadUtil.getRequiredLong(map, "roomId", "ID phong");
        Room room = parseAndValidateRoom(map, roomId);
        return db.executeInTransaction(conn -> {
            Room existing = roomDao.findById(conn, roomId);
            if (existing == null) {
                throw ServerException.notFound("Khong tim thay phong can cap nhat.");
            }
            if (roomDao.existsByRoomCode(conn, room.getRoomCode(), roomId)) {
                throw ServerException.conflict("Ma phong " + room.getRoomCode() + " da ton tai.");
            }
            roomDao.update(conn, room);
            return roomDao.findById(conn, roomId);
        });
    }

    public void deleteRoom(Object data) {
        Map<String, Object> map = PayloadUtil.asRequiredMap(data);
        Long roomId = PayloadUtil.getRequiredLong(map, "roomId", "ID phong");
        db.executeInTransaction(conn -> {
            Room existing = roomDao.findById(conn, roomId);
            if (existing == null) {
                throw ServerException.notFound("Khong tim thay phong can xoa.");
            }
            if (roomDao.hasDependencies(conn, roomId)) {
                throw ServerException.conflict(
                        "Khong the xoa phong vi dang co hop dong hoac dong ho dien nuoc lien ket (DB-07).");
            }
            roomDao.delete(conn, roomId);
            return null;
        });
    }

    private Room parseAndValidateRoom(Map<String, Object> map, Long roomId) {
        String roomCode = PayloadUtil.getRequiredString(map, "roomCode", "ma phong");
        Integer floor = PayloadUtil.getInteger(map, "floor");
        BigDecimal areaM2 = PayloadUtil.getBigDecimal(map, "areaM2");
        if (areaM2 != null && areaM2.compareTo(BigDecimal.ZERO) <= 0) {
            throw ServerException.validation("Dien tich phai lon hon 0.");
        }
        BigDecimal baseRent = PayloadUtil.getRequiredBigDecimal(map, "baseRent", "gia thue co ban");
        if (baseRent.compareTo(BigDecimal.ZERO) < 0) {
            throw ServerException.validation("Gia thue co ban khong duoc am.");
        }
        Integer maxOccupants = PayloadUtil.getInteger(map, "maxOccupants");
        if (maxOccupants == null) {
            maxOccupants = 1;
        }
        if (maxOccupants <= 0) {
            throw ServerException.validation("So nguoi toi da phai lon hon 0.");
        }
        RoomStatus status = PayloadUtil.getEnum(map, "status", RoomStatus.class, RoomStatus.AVAILABLE);
        String description = PayloadUtil.getString(map, "description");

        Room room = new Room();
        room.setRoomId(roomId);
        room.setRoomCode(roomCode);
        room.setFloor(floor);
        room.setAreaM2(areaM2);
        room.setBaseRent(baseRent);
        room.setMaxOccupants(maxOccupants);
        room.setStatus(status);
        room.setDescription(description);
        return room;
    }
}
