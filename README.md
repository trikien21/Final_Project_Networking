# Final_Project_Networking — Rental Management System

Hệ thống quản lý nhà trọ / căn hộ cho thuê theo mô hình **Client–Server TCP/JSON** đa luồng bằng **Java** + **MySQL 8+**.

- **Client, UI & Common (`feature/kien`)**: Java Swing, `SocketClient`, `JsonUtil`, `ProtocolConstants`, 11 Models & 13 Enums.
- **Server & Database (`feature/quyen`)**: TCP Server đa luồng (`ExecutorService`), phân quyền RBAC (`ADMIN` / `TENANT`), bảo mật mật khẩu `PBKDF2WithHmacSHA256`, quản lý phiên `TokenManager`, giao dịch JDBC (`SELECT ... FOR UPDATE`), schema & dữ liệu mẫu MySQL.

---

## 1. Cấu trúc thư mục

```text
config/
  client.properties       # Địa chỉ & timeout kết nối Server của Client
  server.properties.example # Mẫu cấu hình Server (copy thành server.properties)
  server.properties       # Cấu hình local (đã gitignore để tránh lộ mật khẩu)
database/
  schema.sql              # 11 bảng MySQL 8+ (FK, UNIQUE, CHECK, INDEX)
  seed.sql                # Dữ liệu mẫu (admin, tenant_an, tenant_binh...)
docs/
  protocol.md             # Đặc tả giao thức TCP/JSON (49 actions, 8 mã lỗi)
lib/
  jackson-*.jar           # Jackson 2.17.2 + JavaTimeModule
  mysql-connector-j-*.jar # MySQL JDBC Driver 8.4.0
scripts/
  build.ps1               # Biên dịch toàn bộ src/ -> bin/
  init-db.ps1             # Import schema.sql + seed.sql tự động từ server.properties
  run-server.ps1          # Khởi chạy Server
  run-client.ps1          # Khởi chạy Client Swing
src/
  client/                 # Java Swing Client
  common/                 # DTO, Enums, Models, ProtocolConstants, JsonUtil
  server/                 # config, db, security, dao, service, network, test
```

---

## 2. Thiết lập cơ sở dữ liệu MySQL

1. Cài đặt và khởi động **MySQL 8+** (MySQL Server, XAMPP, Laragon hoặc Docker).
2. Sao chép `config/server.properties.example` thành `config/server.properties` (nếu chưa có) và cập nhật `db.username` / `db.password`:
   ```properties
   db.url=jdbc:mysql://127.0.0.1:3306/rental_management?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8
   db.username=root
   db.password=MAT_KHAU_MYSQL_CUA_BAN
   ```
3. Import schema và dữ liệu mẫu bằng script tự động (khuyên dùng):
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\init-db.ps1
   ```
   *(Để chỉ reset dữ liệu mẫu sạch sau khi test: `powershell -ExecutionPolicy Bypass -File scripts\init-db.ps1 -SeedOnly`.)*

   Hoặc import thủ công trong MySQL CLI:
   ```sql
   SOURCE database/schema.sql;
   SOURCE database/seed.sql;
   ```

---

## 3. Biên dịch & Chạy ứng dụng

### Biên dịch
```powershell
powershell -ExecutionPolicy Bypass -File scripts\build.ps1
```

### Chạy Server
```powershell
powershell -ExecutionPolicy Bypass -File scripts\run-server.ps1
```

### Chạy Client (mở terminal mới)
```powershell
powershell -ExecutionPolicy Bypass -File scripts\run-client.ps1
```

---

## 4. Tài khoản mẫu (`database/seed.sql`)

| Username | Password | Vai trò | Trạng thái | Ghi chú |
| :--- | :--- | :--- | :--- | :--- |
| `admin` | `admin123` | `ADMIN` | `ACTIVE` | Quản trị toàn hệ thống |
| `tenant_an` | `tenant123` | `TENANT` | `ACTIVE` | Liên kết `Nguyen Van An` (Phòng `P101`) |
| `tenant_binh` | `tenant123` | `TENANT` | `LOCKED` | Tài khoản bị khóa (test từ chối đăng nhập) |

---

## 5. Kiểm thử Server

- **Unit test offline (không cần MySQL):**
  ```powershell
  java -cp "bin;lib/*" server.test.ServerVerificationTest
  ```
- **Integration & Concurrency test (cần MySQL đã import `schema.sql` + `seed.sql` và Server đang chạy):**
  ```powershell
  java -cp "bin;lib/*" server.test.ServerVerificationTest --live
  ```
  *(Lưu ý: test `--live` sẽ tạo thêm dữ liệu test trong DB; nên import lại `seed.sql` sau khi test nếu muốn khôi phục dữ liệu sạch.)*
