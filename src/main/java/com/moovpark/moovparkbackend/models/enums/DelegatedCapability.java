package com.moovpark.moovparkbackend.models.enums;

/**
 * DelegatedCapability — nhóm tính năng mà ROOT (Center/Complex) có thể UỶ QUYỀN
 * cho chi nhánh con (zone/sub-partner) tự quản lý (branch delegation Phase 2).
 *
 * <p>WHY enum thay vì boolean flags rời rạc trên Partner:
 * <ul>
 *   <li>Mở rộng dễ: thêm capability mới = thêm 1 hằng, không ALTER thêm cột.</li>
 *   <li>Lưu gọn dạng JSON array {@code ["MANAGE_STAFF", ...]} trong 1 cột —
 *       mirror cách bankAccounts/passConfigs đã làm trên Partner.</li>
 *   <li>Map 1:1 với CAPABILITY_GATED_ROUTES bên FE để gate menu/route đồng bộ.</li>
 * </ul>
 *
 * <p>Chỉ có nghĩa với chi nhánh con (parentId != null). Root luôn full quyền nên
 * bỏ qua tập này — xem {@code DelegationGuard}.
 */
public enum DelegatedCapability {

    /** Tự tạo/sửa/khoá nhân viên của chi nhánh (Phase 1 staff branch đã sẵn sàng). */
    MANAGE_STAFF("Quản lý nhân viên"),

    /** Tự cấp/quét MoovPass tại chi nhánh (Phase 3). */
    MANAGE_MOOVPASS("Quản lý MoovPass"),

    /** Cấp và thu hồi chứng chỉ cho học viên thuộc phạm vi chi nhánh. */
    MANAGE_CERTIFICATES("Cấp chứng chỉ"),

    /** Tự tạo/sửa/xóa mẫu chứng chỉ riêng; không ảnh hưởng mẫu kế thừa từ root. */
    MANAGE_CERTIFICATE_TEMPLATES("Quản lý mẫu chứng chỉ"),

    /** Tự xem/lập báo cáo của chi nhánh (Phase 4). */
    MANAGE_REPORTS("Quản lý báo cáo"),

    /** Tự quản lý học viên "nhà" của chi nhánh (Phase 5). */
    MANAGE_STUDENTS("Quản lý học viên"),

    /** Tự quản lý tài khoản ngân hàng RIÊNG của chi nhánh để thu học phí (Phase 6). */
    MANAGE_BANK_ACCOUNTS("Quản lý tài khoản ngân hàng"),

    /**
     * Tự kết nối cổng thanh toán online RIÊNG (PayOS...) để thu tiền về đúng
     * tài khoản chi nhánh.
     *
     * <p>WHY tách khỏi {@link #MANAGE_BANK_ACCOUNTS} thay vì dùng chung 1 quyền:
     * STK chỉ là thông tin hiển thị để khách tự chuyển khoản; cổng thanh toán là
     * CREDENTIAL (api-key/checksum-key) tự động hoá thu tiền — root có thể muốn
     * cho chi nhánh khai STK riêng nhưng vẫn giữ cổng online tập trung, hoặc
     * ngược lại. Gộp 1 quyền là ép 2 quyết định khác nhau đi chung.</p>
     *
     * <p>Chi nhánh CHƯA được uỷ quyền (hoặc được uỷ quyền nhưng chưa kết nối)
     * vẫn thu online được — {@code TuitionPaymentGatewayResolver} tự fallback lên
     * cổng của root, nhưng khi đó tiền về tài khoản ROOT chứ không phải chi nhánh.</p>
     */
    MANAGE_PAYMENT_PROVIDER("Kết nối cổng thanh toán"),

    /** Tự đăng tin và xử lý ứng viên của chi nhánh; root vẫn nhìn thấy toàn chuỗi. */
    MANAGE_RECRUITMENT("Quản lý tuyển dụng"),

    /** Đề xuất phụ cấp/thưởng/trừ cho staff branch; root vẫn là bên duyệt và chi. */
    PREPARE_BRANCH_PAYROLL("Chuẩn bị dữ liệu lương chi nhánh"),

    /** Tự gửi thông báo cho LỚP của chi nhánh (Phase 7 — bắt buộc nhắm theo lớp). */
    MANAGE_NOTIFICATIONS("Quản lý thông báo");

    private final String label;

    DelegatedCapability(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
