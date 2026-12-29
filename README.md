# Final_Project_Networking — Rental Management System

Hệ thống quản lý nhà trọ / căn hộ cho thuê theo mô hình **Client–Server TCP/JSON** đa luồng bằng **Java** + **MySQL 8+**.

- Nguyễn Tấn Quyền phụ trách Client và giao diện Swing.
- Châu Trí Kiên phụ trách Server và MySQL.

## Chạy trên hai máy Windows cùng Wi-Fi

Hai máy cần JDK 21. Chỉ máy Kiên cần MySQL Server 8.0 cài tại `C:\Program Files\MySQL\MySQL Server 8.0`. Giải nén project trên từng máy. Dùng Wi-Fi tin cậy và tài khoản mẫu vì Socket hiện chưa mã hóa đường truyền.

1. Kiên mở **ChayServerLAN.cmd** và đợi dòng `TCP Server dang lang nghe`. Đọc cho Quyền địa chỉ ở dòng `IP NHAP TREN MAY CLIENT`. Giữ cửa sổ này mở.
2. Quyền mở **ChayClientLAN.cmd** và nhập IP vừa nhận, ví dụ `192.168.1.10`. Chỉ nhập IP, không thêm `:5050`. Bấm **Kiểm tra** để thử kết nối hoặc đăng nhập trực tiếp bằng tài khoản ở mục 4.
3. Muốn trình bày hai vai trò, mở thêm một Client rồi nhập cùng IP. Dùng **Đăng nhập** để làm việc với dữ liệu của Kiên.
4. Khi xong, đóng các Client rồi nhấn **Ctrl+C** ở cửa sổ Server. Nếu đổi mạng, khởi động lại Server và xem IP mới.

Nếu không kết nối được, kiểm tra hai máy có cùng Wi-Fi và mạng có cho phép các thiết bị liên lạc với nhau không. Nếu Windows hỏi, chỉ cho phép Java trên mạng riêng tin cậy. Có thể kiểm tra từ PowerShell máy Quyền bằng `Test-NetConnection 192.168.1.10 -Port 5050` với IP thật của Kiên. Không cần mở cổng MySQL.

Hai chế độ dùng chung dữ liệu `.demo/` trên **máy chạy Server**. Dữ liệu giữa hai máy không tự đồng bộ. Chỉ mở một trong hai file **ChayServerLAN.cmd** hoặc **ChayDemo.cmd** trên cùng máy. Không gửi thư mục `.demo/` hoặc file `config/server.properties` cho người khác.

## Chạy một máy trên Windows

1. Nhấp đúp **ChayDemo.cmd** ở thư mục gốc và giữ IP mặc định `127.0.0.1`. Cần JDK 21 trên PATH và MySQL Server 8.0 ở thư mục cài đặt mặc định. Lần đầu có thể mất khoảng một phút.
2. Dùng tài khoản mẫu ở mục 4 rồi bấm **Đăng nhập**. Hai nút **Thử** dùng dữ liệu tạm trong bộ nhớ.
3. Khi kết thúc, đóng cửa sổ đăng nhập hoặc Dashboard và đợi cửa sổ lệnh tự đóng. Đừng tắt cửa sổ lệnh trước.

Script chạy MySQL riêng ở 127.0.0.1 cổng 3307 và Java Server ở cổng 5050. Dữ liệu trong `.demo/` chỉ khởi tạo lần đầu và được giữ lại sau khi đóng. Không gửi thư mục này cho người khác. Không cần chạy `init-db.ps1` cho bản demo.

### Kịch bản trình bày

- Mở **Phòng trọ → Người thuê → Hợp đồng** để xem dữ liệu liên kết. Hợp đồng số 1 thuộc phòng P101.
- Vào **Điện nước**, xem chỉ số tháng 11/2026. Trong **Hóa đơn**, nhập ID hợp đồng 1 và kỳ `2026-11-01`, bấm **Lấy tiền phòng và điện nước**. Tiền phòng 3.000.000 đồng, điện 299.250 đồng, nước 144.000 đồng. Kỳ này đã có hóa đơn mẫu nên chỉ xem, không lập lại.
- Để lập mới, chọn kỳ chưa có hóa đơn. Khi ghi chỉ số, chọn ID đơn giá trong danh sách. Sau đó bấm **Lấy tiền phòng và điện nước** ở màn hình hóa đơn. Hạn thanh toán tự điền theo ngày trong hợp đồng của tháng kế tiếp. Nếu thiếu chỉ số, khoản tương ứng hiển thị 0. Bấm **Làm mới** để nhập tay.
- Kiểm tra các khoản thu rồi bấm **Lưu nháp**. Chọn dòng vừa lưu, kiểm tra hạn thanh toán và bấm **Phát hành**. Có thể sửa hạn ngay trước khi phát hành. Người thuê chỉ thấy hóa đơn sau khi phát hành. Hủy hóa đơn vẫn giữ kỳ đã lập, kể cả bản nháp.
- Trong **Thanh toán**, nhập mã giao dịch mới, ID hóa đơn đã phát hành và số tiền. Quay lại **Hóa đơn** để xem số dư.
- Đăng xuất, đăng nhập bằng tài khoản người thuê. Khi mở hồ sơ hoặc hóa đơn, ứng dụng nhắc các hóa đơn chưa thanh toán hết đã quá hạn hoặc đến hạn trong 3 ngày tới. Mục **Thông báo** có các tin phát hành hóa đơn và ghi nhận thanh toán.

Để chạy thêm Client, mở PowerShell ở thư mục gốc và chạy `powershell -ExecutionPolicy Bypass -File scripts\run-client.ps1`. Giữ Client đầu tiên mở để Server tiếp tục chạy.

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
  protocol.md             # Đặc tả giao thức TCP/JSON (53 action, 8 mã kết quả)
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

**Chỉ áp dụng khi tự chuẩn bị Database riêng.** Script tạo lại bảng và xóa dữ liệu cũ, kể cả khi dùng `-SeedOnly` để nạp lại dữ liệu mẫu. Chỉ dùng trên Database thử nghiệm có thể xóa.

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
  **Chú ý** `--live` ghi dữ liệu. Chỉ chạy trên bản thử nghiệm riêng có dữ liệu mẫu mới. Không chạy trên dữ liệu dùng để báo cáo hoặc nhập lại dữ liệu mẫu vào cơ sở dữ liệu đang dùng.
