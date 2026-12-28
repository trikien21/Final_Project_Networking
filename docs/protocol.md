# Đặc tả giao thức TCP/JSON – Rental Management System

Tài liệu thống nhất giữa **Client (Quyền)** và **Server & Database (Kiên)** dựa trên package dùng chung `src/common/`.

---

## 1. Quy ước truyền nhận qua TCP Socket

- **Cổng mặc định:** `5050` (`ProtocolConstants.DEFAULT_PORT`)
- **Mã hóa:** `UTF-8` (`ProtocolConstants.CHARSET`)
- **Phân tách gói tin:** Mỗi thông điệp là **1 dòng JSON duy nhất**, kết thúc bằng ký tự xuống dòng `LF (\n)` (`ProtocolConstants.LINE_DELIMITER`). Hai phía đọc bằng `BufferedReader.readLine()`.
- **Mô hình xử lý:** Tại một thời điểm, mỗi kết nối TCP chỉ có **1 Request đang chờ 1 Response**. Server xử lý đa luồng (`ClientHandler` / `ExecutorService`).
- **Tiện ích JSON dùng chung:** `common.protocol.JsonUtil` (Jackson + `JavaTimeModule`, tắt timestamp cho `LocalDate` / `LocalDateTime`, bỏ qua field lạ `FAIL_ON_UNKNOWN_PROPERTIES = false`).
- **Bảo mật:**
  - Client không truy cập MySQL và không gửi câu SQL.
  - Model `common.model.User` **không** chứa `passwordHash`.
  - Mọi request (trừ `PING`, `LOGIN`) phải gửi kèm `token` và Server kiểm tra quyền (`ADMIN` / `TENANT`).

---

## 2. Cấu trúc `Request` và `Response`

### Request (`common.dto.Request`)
```json
{
  "action": "ADD_ROOM",
  "token": "jwt-hoac-session-token",
  "data": {
    "roomCode": "P103",
    "floor": 1,
    "areaM2": 22.5,
    "baseRent": 3200000,
    "maxOccupants": 2,
    "status": "AVAILABLE",
    "description": "Phong co cua so"
  }
}
```

### Response (`common.dto.Response`)
```json
{
  "success": true,
  "code": "OK",
  "message": "Them phong thanh cong.",
  "data": {
    "roomId": 5,
    "roomCode": "P103",
    "status": "AVAILABLE"
  }
}
```

### Phản hồi lỗi
```json
{
  "success": false,
  "code": "CONFLICT",
  "message": "Ma phong P103 da ton tai.",
  "data": null
}
```

---

## 3. Mã trạng thái / mã lỗi chuẩn (`ProtocolConstants.CODE_*`)

| Hằng số | Giá trị | Ý nghĩa |
| :--- | :--- | :--- |
| `CODE_OK` | `OK` | Thành công. |
| `CODE_BAD_REQUEST` | `BAD_REQUEST` | JSON lỗi hoặc `action` không hợp lệ. |
| `CODE_VALIDATION_ERROR` | `VALIDATION_ERROR` | Dữ liệu đầu vào vi phạm quy tắc nghiệp vụ. |
| `CODE_UNAUTHORIZED` | `UNAUTHORIZED` | Chưa đăng nhập hoặc `token` hết hạn/không hợp lệ. |
| `CODE_FORBIDDEN` | `FORBIDDEN` | Không đủ quyền (ví dụ: `TENANT` gọi API của `ADMIN` hoặc xem dữ liệu người khác). |
| `CODE_NOT_FOUND` | `NOT_FOUND` | Không tìm thấy bản ghi. |
| `CODE_CONFLICT` | `CONFLICT` | Trùng khóa UNIQUE (mã phòng, hóa đơn cùng kỳ, hợp đồng trùng ngày…). |
| `CODE_INTERNAL_ERROR` | `INTERNAL_ERROR` | Lỗi Server hoặc lỗi cơ sở dữ liệu. |

---

## 4. Danh sách đầy đủ các `ACTION_*`

### 4.1. Hệ thống & Xác thực (F01)
| Hằng số | Giá trị | Quyền | `data` gửi lên | `data` trả về |
| :--- | :--- | :--- | :--- | :--- |
| `ACTION_PING` | `PING` | Public | `null` | `"PONG"` |
| `ACTION_LOGIN` | `LOGIN` | Public | `{ username, password }` | `{ token, user: User }` |
| `ACTION_LOGOUT` | `LOGOUT` | Đã đăng nhập | `null` | `null` |
| `ACTION_GET_CURRENT_USER` | `GET_CURRENT_USER` | Đã đăng nhập | `null` | `User` |
| `ACTION_CHANGE_PASSWORD` | `CHANGE_PASSWORD` | Đã đăng nhập | `{ oldPassword, newPassword }` | `null` |

### 4.2. Quản lý phòng (F02)
| Hằng số | Giá trị | Quyền | `data` gửi lên | `data` trả về |
| :--- | :--- | :--- | :--- | :--- |
| `ACTION_GET_ALL_ROOMS` | `GET_ALL_ROOMS` | ADMIN | `null` | `List<Room>` |
| `ACTION_GET_ROOM_BY_ID` | `GET_ROOM_BY_ID` | ADMIN | `{ roomId }` | `Room` |
| `ACTION_SEARCH_ROOMS` | `SEARCH_ROOMS` | ADMIN | `{ keyword, status }` | `List<Room>` |
| `ACTION_ADD_ROOM` | `ADD_ROOM` | ADMIN | `Room` (không cần `roomId`) | `Room` |
| `ACTION_UPDATE_ROOM` | `UPDATE_ROOM` | ADMIN | `Room` (có `roomId`) | `Room` |
| `ACTION_DELETE_ROOM` | `DELETE_ROOM` | ADMIN | `{ roomId }` | `null` |

### 4.3. Quản lý người thuê (F03)
| Hằng số | Giá trị | Quyền | `data` gửi lên | `data` trả về |
| :--- | :--- | :--- | :--- | :--- |
| `ACTION_GET_ALL_TENANTS` | `GET_ALL_TENANTS` | ADMIN | `null` | `List<Tenant>` |
| `ACTION_GET_TENANT_BY_ID` | `GET_TENANT_BY_ID` | ADMIN | `{ tenantId }` | `Tenant` |
| `ACTION_SEARCH_TENANTS` | `SEARCH_TENANTS` | ADMIN | `{ keyword, status }` | `List<Tenant>` |
| `ACTION_ADD_TENANT` | `ADD_TENANT` | ADMIN | `Tenant` | `Tenant` |
| `ACTION_UPDATE_TENANT` | `UPDATE_TENANT` | ADMIN | `Tenant` (có `tenantId`) | `Tenant` |
| `ACTION_DELETE_TENANT` | `DELETE_TENANT` | ADMIN | `{ tenantId }` | `null` |

### 4.4. Quản lý hợp đồng (F04)
| Hằng số | Giá trị | Quyền | `data` gửi lên | `data` trả về |
| :--- | :--- | :--- | :--- | :--- |
| `ACTION_GET_ALL_CONTRACTS` | `GET_ALL_CONTRACTS` | ADMIN | `null` | `List<Contract>` (kèm `roomCode`, `tenantName`) |
| `ACTION_GET_CONTRACT_BY_ID` | `GET_CONTRACT_BY_ID` | ADMIN | `{ contractId }` | `Contract` |
| `ACTION_CREATE_CONTRACT` | `CREATE_CONTRACT` | ADMIN | `Contract` | `Contract` |
| `ACTION_UPDATE_CONTRACT` | `UPDATE_CONTRACT` | ADMIN | `Contract` (có `contractId`) | `Contract` |
| `ACTION_ACTIVATE_CONTRACT` | `ACTIVATE_CONTRACT` | ADMIN | `{ contractId }` | `Contract` |
| `ACTION_END_CONTRACT` | `END_CONTRACT` | ADMIN | `{ contractId }` | `Contract` |
| `ACTION_TERMINATE_CONTRACT` | `TERMINATE_CONTRACT` | ADMIN | `{ contractId }` | `Contract` |

### 4.5. Quản lý điện nước (Utility)
| Hằng số | Giá trị | Quyền | `data` gửi lên | `data` trả về |
| :--- | :--- | :--- | :--- | :--- |
| `ACTION_GET_UTILITY_RATES` | `GET_UTILITY_RATES` | ADMIN | `null` | `List<UtilityRate>` |
| `ACTION_ADD_UTILITY_RATE` | `ADD_UTILITY_RATE` | ADMIN | `UtilityRate` | `UtilityRate` |
| `ACTION_GET_UTILITY_METERS` | `GET_UTILITY_METERS` | ADMIN | `null` | `List<UtilityMeter>` |
| `ACTION_ADD_UTILITY_METER` | `ADD_UTILITY_METER` | ADMIN | `UtilityMeter` | `UtilityMeter` |
| `ACTION_GET_UTILITY_READINGS` | `GET_UTILITY_READINGS` | ADMIN | `null` | `List<UtilityReading>` |
| `ACTION_RECORD_UTILITY_READING` | `RECORD_UTILITY_READING` | ADMIN | `UtilityReading` | `UtilityReading` (kèm `consumption`, `amount`) |

### 4.6. Quản lý hóa đơn (F05)
| Hằng số | Giá trị | Quyền | `data` gửi lên | `data` trả về |
| :--- | :--- | :--- | :--- | :--- |
| `ACTION_GET_ALL_INVOICES` | `GET_ALL_INVOICES` | ADMIN | `null` | `List<Invoice>` (kèm `paidAmount`, `remainingAmount`) |
| `ACTION_GET_INVOICE_DETAIL` | `GET_INVOICE_DETAIL` | ADMIN / chủ hóa đơn | `{ invoiceId }` | `Invoice` (có `details`) |
| `ACTION_CREATE_INVOICE` | `CREATE_INVOICE` | ADMIN | `Invoice` (kèm `details`) | `Invoice` |
| `ACTION_ISSUE_INVOICE` | `ISSUE_INVOICE` | ADMIN | `{ invoiceId, dueDate? }` (bỏ trống trường này để giữ hạn cũ, hạn không trước ngày phát hành) | `Invoice` |
| `ACTION_CANCEL_INVOICE` | `CANCEL_INVOICE` | ADMIN | `{ invoiceId }` | `Invoice` |

### 4.7. Quản lý thanh toán (F06)
| Hằng số | Giá trị | Quyền | `data` gửi lên | `data` trả về |
| :--- | :--- | :--- | :--- | :--- |
| `ACTION_GET_ALL_PAYMENTS` | `GET_ALL_PAYMENTS` | ADMIN | `null` | `List<Payment>` |
| `ACTION_GET_PAYMENTS_BY_INVOICE` | `GET_PAYMENTS_BY_INVOICE` | ADMIN / chủ hóa đơn | `{ invoiceId }` | `List<Payment>` |
| `ACTION_RECORD_PAYMENT` | `RECORD_PAYMENT` | ADMIN | `Payment` | `Payment` |
| `ACTION_VOID_PAYMENT` | `VOID_PAYMENT` | ADMIN | `{ paymentId }` | `Payment` |

### 4.8. Quản lý tài khoản (F07)
| Hằng số | Giá trị | Quyền | `data` gửi lên | `data` trả về |
| :--- | :--- | :--- | :--- | :--- |
| `ACTION_GET_ALL_USERS` | `GET_ALL_USERS` | ADMIN | `null` | `List<User>` |
| `ACTION_CREATE_USER` | `CREATE_USER` | ADMIN | `{ username, password, role, tenantId, status }` | `User` |
| `ACTION_UPDATE_USER_STATUS` | `UPDATE_USER_STATUS` | ADMIN | `{ userId, status }` | `User` |
| `ACTION_RESET_PASSWORD` | `RESET_PASSWORD` | ADMIN | `{ userId, newPassword }` | `null` |

### 4.9. Thống kê (F08)
| Hằng số | Giá trị | Quyền | `data` gửi lên | `data` trả về |
| :--- | :--- | :--- | :--- | :--- |
| `ACTION_GET_DASHBOARD_SUMMARY` | `GET_DASHBOARD_SUMMARY` | ADMIN | `null` | `{ totalRooms, availableRooms, occupiedRooms, activeContracts, totalRevenue, overdueCount }` |
| `ACTION_GET_OVERDUE_INVOICES` | `GET_OVERDUE_INVOICES` | ADMIN | `null` | `List<Map>` (`invoiceCode`, `fullName`, `phone`, `dueDate`, `totalAmount`, `paidAmount`, `remainingAmount`) |

### 4.10. Thông báo
| Hằng số | Giá trị | Quyền | `data` gửi lên | `data` trả về |
| :--- | :--- | :--- | :--- | :--- |
| `ACTION_GET_ALL_NOTIFICATIONS` | `GET_ALL_NOTIFICATIONS` | ADMIN | `null` | `List<Notification>` |
| `ACTION_GET_MY_NOTIFICATIONS` | `GET_MY_NOTIFICATIONS` | Đã đăng nhập | `null` | `List<Notification>` |
| `ACTION_CREATE_NOTIFICATION` | `CREATE_NOTIFICATION` | ADMIN | `Notification` | `Notification` |
| `ACTION_MARK_NOTIFICATION_READ` | `MARK_NOTIFICATION_READ` | Chủ thông báo / ADMIN | `{ notificationId }` | `Notification` |

### 4.11. Cổng người thuê (F09)
| Hằng số | Giá trị | Quyền | `data` gửi lên | `data` trả về |
| :--- | :--- | :--- | :--- | :--- |
| `ACTION_GET_MY_PROFILE` | `GET_MY_PROFILE` | TENANT | `null` | `{ fullName, nationalId, phone, email, roomCode, floor, areaM2, monthlyRent, contractCode, contractStatus }` |
| `ACTION_GET_MY_CONTRACTS` | `GET_MY_CONTRACTS` | TENANT | `null` | `List<Contract>` |
| `ACTION_GET_MY_INVOICES` | `GET_MY_INVOICES` | TENANT | `null` | `List<Invoice>` |
| `ACTION_GET_MY_PAYMENTS` | `GET_MY_PAYMENTS` | TENANT | `null` | `List<Payment>` |

---

## 5. Ràng buộc Enum dùng chung (`src/common/enums/`)

Các enum khớp 100% với cột `ENUM` trong `database/schema.sql`:
- `UserRole`: `ADMIN`, `TENANT`
- `UserStatus`: `ACTIVE`, `LOCKED`, `INACTIVE`
- `TenantStatus`: `ACTIVE`, `INACTIVE`
- `RoomStatus`: `AVAILABLE`, `OCCUPIED`, `MAINTENANCE`, `INACTIVE`
- `ContractStatus`: `DRAFT`, `ACTIVE`, `ENDED`, `TERMINATED`, `CANCELLED`
- `UtilityType`: `ELECTRICITY`, `WATER`
- `MeterStatus`: `ACTIVE`, `INACTIVE`
- `InvoiceStatus`: `DRAFT`, `ISSUED`, `PARTIALLY_PAID`, `PAID`, `CANCELLED`
- `InvoiceItemType`: `RENT`, `ELECTRICITY`, `WATER`, `SERVICE`, `OTHER`
- `PaymentMethod`: `CASH`, `BANK_TRANSFER`, `QR`
- `PaymentStatus`: `COMPLETED`, `VOIDED`
- `NotificationType`: `INVOICE_ISSUED`, `PAYMENT_DUE`, `PAYMENT_OVERDUE`, `PAYMENT_RECEIVED`, `GENERAL`
- `NotificationStatus`: `PENDING`, `SENT`, `FAILED`, `CANCELLED`
