package client;

import java.io.IOException;
import java.util.Map;

// Chỉ đổi cách hiển thị. Khi lưu hoặc lọc vẫn dùng mã gốc của máy chủ.
public final class Vietnamese {
    private Vietnamese() {}

    public static void checkSuccess(Map<String, Object> response) throws IOException {
        if (Boolean.TRUE.equals(response.get("success"))) return;
        String code = String.valueOf(response.get("code"));
        String message = String.valueOf(response.get("message"));
        throw new IOException(error(code, message));
    }

    // Một số thông báo cũ của máy chủ không có dấu và dùng chung mã lỗi.
    private static String error(String code, String message) {
        if (message.startsWith("Ten dang nhap hoac")) return "Tên đăng nhập hoặc mật khẩu không đúng.";
        if (message.startsWith("Tai khoan da bi khoa")) return "Tài khoản đã bị khóa. Hãy liên hệ quản trị viên.";
        if (message.startsWith("Tai khoan khong o")) return "Tài khoản đã ngừng hoạt động.";
        if (message.startsWith("Khong the tu khoa")) return "Bạn không thể khóa tài khoản đang sử dụng.";
        if (message.contains("DB-03")) return "Phòng đã có hợp đồng trong khoảng thời gian này.";
        if (message.contains("DB-04")) return "Chỉ số mới không được nhỏ hơn chỉ số cũ.";
        if (message.contains("DB-05")) return "Đồng hồ đã được ghi chỉ số cho kỳ này.";
        if (message.contains("DB-06")) return "Hợp đồng đã có hóa đơn trong kỳ này.";
        if (message.contains("DB-07")) return "Không thể xóa vì còn dữ liệu liên kết.";
        if (message.contains("DB-08")) return "Không thể hủy hóa đơn đã có thanh toán.";
        if (message.contains("DB-09")) return "Số tiền thu vượt quá số tiền còn nợ.";
        if (message.startsWith("Chi co the kich hoat")) return "Chỉ có thể kích hoạt hợp đồng nháp.";
        if (message.startsWith("Chi co the phat hanh")) return "Chỉ có thể phát hành hóa đơn nháp.";
        if (message.startsWith("Chi co the")) return "Hợp đồng chưa có hiệu lực hoặc đã kết thúc.";
        if (message.startsWith("Hoa don da duoc thanh toan")) return "Hóa đơn đã thanh toán đủ.";
        if (message.startsWith("Hoa don o trang thai DRAFT")) return "Hãy phát hành hóa đơn trước khi thu tiền.";
        if (message.startsWith("Hoa don da bi huy") || message.startsWith("Hoa don nay da bi huy")) return "Hóa đơn đã bị hủy.";
        if (message.startsWith("Giao dich nay da bi huy")) return "Giao dịch này đã bị hủy.";
        if (message.startsWith("Ngay den han khong")) return "Hạn thanh toán không được trước ngày phát hành.";
        if (message.startsWith("Da ton tai don gia")) return "Đã có đơn giá cho dịch vụ vào ngày này.";
        if (message.endsWith("da co tai khoan lien ket.")) return "Người thuê đã có tài khoản.";
        if (message.endsWith("da ton tai.")) return "Thông tin đã tồn tại. Vui lòng kiểm tra lại.";
        if (message.endsWith("khong ton tai.")) return "Không tìm thấy dữ liệu liên kết. Vui lòng kiểm tra ID.";
        if (message.startsWith("Số tiền thu")) return message;
        if (message.startsWith("Hợp đồng đã có") || message.startsWith("Hạn thanh toán")) return message;
        if (message.startsWith("Đồng hồ") || message.startsWith("Đơn giá")) return message;
        return switch (code) {
            case "UNAUTHORIZED" -> "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.";
            case "FORBIDDEN" -> "Bạn không có quyền thực hiện thao tác này.";
            case "NOT_FOUND" -> "Không tìm thấy dữ liệu. Vui lòng tải lại danh sách.";
            case "CONFLICT" -> "Dữ liệu bị trùng hoặc đang được sử dụng.";
            case "BAD_REQUEST", "VALIDATION_ERROR" -> "Dữ liệu không hợp lệ. Vui lòng kiểm tra lại.";
            default -> "Máy chủ không xử lý được yêu cầu. Vui lòng thử lại.";
        };
    }

    public static String label(Object value) {
        if (value == null) return "";
        return switch (value.toString()) {
            case "TAT CA" -> "Tất cả";
            case "ADMIN" -> "Quản trị viên";
            case "TENANT" -> "Người thuê";
            case "ACTIVE" -> "Đang hoạt động";
            case "INACTIVE" -> "Ngừng hoạt động";
            case "LOCKED" -> "Đã khóa";
            case "AVAILABLE" -> "Còn trống";
            case "OCCUPIED" -> "Đang cho thuê";
            case "MAINTENANCE" -> "Đang bảo trì";
            case "DRAFT" -> "Bản nháp";
            case "ENDED" -> "Đã kết thúc";
            case "TERMINATED" -> "Đã chấm dứt";
            case "CANCELLED", "VOIDED" -> "Đã hủy";
            case "ISSUED" -> "Đã phát hành";
            case "PARTIALLY_PAID" -> "Đã trả một phần";
            case "PAID" -> "Đã thanh toán";
            case "RENT" -> "Tiền phòng";
            case "ELECTRICITY" -> "Điện";
            case "WATER" -> "Nước";
            case "SERVICE" -> "Dịch vụ";
            case "OTHER" -> "Khác";
            case "CASH" -> "Tiền mặt";
            case "BANK_TRANSFER" -> "Chuyển khoản";
            case "QR" -> "Mã QR";
            case "COMPLETED" -> "Đã hoàn tất";
            case "INVOICE_ISSUED" -> "Phát hành hóa đơn";
            case "PAYMENT_DUE" -> "Đến hạn thanh toán";
            case "PAYMENT_OVERDUE" -> "Quá hạn thanh toán";
            case "PAYMENT_RECEIVED" -> "Đã nhận tiền";
            case "GENERAL" -> "Thông báo chung";
            case "PENDING" -> "Chờ gửi";
            case "SENT" -> "Đã gửi";
            case "FAILED" -> "Gửi thất bại";
            default -> value.toString();
        };
    }
}
