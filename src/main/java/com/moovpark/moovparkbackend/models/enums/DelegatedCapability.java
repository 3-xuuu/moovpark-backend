package com.moovpark.moovparkbackend.models.enums;

import java.util.List;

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
    MANAGE_STAFF("Manage staff"),

    /** Tự cấp/quét MoovPass tại chi nhánh (Phase 3). */
    MANAGE_MOOVPASS("Manage MoovPass"),

    /** Cấp và thu hồi chứng chỉ cho học viên thuộc phạm vi chi nhánh. */
    MANAGE_CERTIFICATES("Issue certificates"),

    /** Tự tạo/sửa/xóa mẫu chứng chỉ riêng; không ảnh hưởng mẫu kế thừa từ root. */
    MANAGE_CERTIFICATE_TEMPLATES("Manage certificate templates"),

    /** Tự xem/lập báo cáo của chi nhánh (Phase 4). */
    MANAGE_REPORTS("Manage reports"),

    /** Tự quản lý học viên "nhà" của chi nhánh (Phase 5). */
    MANAGE_STUDENTS("Manage students"),

    /** Tự quản lý tài khoản ngân hàng RIÊNG của chi nhánh để thu học phí (Phase 6). */
    MANAGE_BANK_ACCOUNTS("Manage bank accounts"),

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
    MANAGE_PAYMENT_PROVIDER("Connect payment gateway"),

    /** Tự đăng tin và xử lý ứng viên của chi nhánh; root vẫn nhìn thấy toàn chuỗi. */
    MANAGE_RECRUITMENT("Manage recruitment"),

    /**
     * Chi nhánh tự chạy bảng lương (P4.10, docs/ROLE_FUNCTION_MAP.md §11.13): có kỳ lương
     * riêng — tự ký hợp đồng, đặt khấu trừ, tính, chốt, chi; TRỤ SỞ duyệt. Tắt thì trụ sở trả
     * lương nhân viên + buổi dạy của chi nhánh. Tên enum giữ nguyên để không phải migrate
     * dữ liệu {@code delegated_capabilities} đã lưu.
     */
    PREPARE_BRANCH_PAYROLL("Run branch payroll"),

    /** Tự gửi thông báo cho LỚP của chi nhánh (Phase 7 — bắt buộc nhắm theo lớp). */
    MANAGE_NOTIFICATIONS("Manage notifications"),

    /**
     * Tự thêm giáo viên mới (hồ sơ vào pool của root, tự gán vào chi nhánh) và sửa/khoá
     * giáo viên CHỈ dạy ở chi nhánh mình — docs/ROLE_FUNCTION_MAP.md §11.11.
     *
     * <p>WHY không cho sửa giáo viên dạy nhiều chi nhánh: chi nhánh A khoá nhầm người đang
     * dạy ở chi nhánh B là mất lớp của B. Giáo viên dùng chung thì root quản.</p>
     */
    MANAGE_TEACHERS("Manage teachers");

    /**
     * Công tắc bật sẵn khi root tạo CHI NHÁNH của CENTER (§11, P4.8): chi nhánh tự vận hành
     * ngay, root vẫn tắt được từng cái ở màn Chi nhánh.
     *
     * <p>Không có trong danh sách (root tự bật khi cần):
     * <ul>
     *   <li>{@link #MANAGE_BANK_ACCOUNTS}, {@link #MANAGE_PAYMENT_PROVIDER} — đổi nơi tiền về,
     *       root phải xét từng chi nhánh.</li>
     *   <li>{@link #MANAGE_CERTIFICATE_TEMPLATES} — mẫu chứng chỉ là nhận diện thương hiệu.</li>
     * </ul>
     *
     * <p>WHY chỉ CENTER: khu của COMPLEX mặc định là khu tự vận hành — chỉ là khu vực trong tổ
     * hợp, không có nhân sự/tiền riêng (§11.2), nên tạo ra với danh sách rỗng.</p>
     */
    public static List<DelegatedCapability> newBranchDefaults() {
        return List.of(
                MANAGE_STAFF, MANAGE_RECRUITMENT, MANAGE_TEACHERS, MANAGE_STUDENTS,
                MANAGE_MOOVPASS, MANAGE_REPORTS, MANAGE_CERTIFICATES, MANAGE_NOTIFICATIONS,
                PREPARE_BRANCH_PAYROLL);
    }

    /**
     * Chi nhánh đầu tiên tự tạo cùng CENTER (P4.7, docs/ROLE_FUNCTION_MAP.md §11.8) — như
     * {@link #newBranchDefaults()} nhưng KHÔNG có {@link #PREPARE_BRANCH_PAYROLL}.
     *
     * <p>WHY: chi nhánh này không có tài khoản đăng nhập riêng; chủ chuỗi vận hành nó qua bộ chọn
     * chi nhánh. Chi nhánh tự chạy lương thì kỳ lương chỉ chính chi nhánh sửa được (P4.10) — tức
     * là không ai sửa được. Để trụ sở trả lương cho mọi người, như trung tâm một cơ sở vẫn làm.
     * V16 backfill ghi đúng danh sách này — đổi ở đây thì xem lại V16.</p>
     */
    public static List<DelegatedCapability> firstBranchDefaults() {
        return newBranchDefaults().stream().filter(c -> c != PREPARE_BRANCH_PAYROLL).toList();
    }

    /**
     * Công tắc LUÔN BẬT ở node do công ty khác vận hành ({@link OperatedBy#THIRD_PARTY} — chi
     * nhánh nhượng quyền, khu cho thuê; P4.2, docs/ROLE_FUNCTION_MAP.md §11.12): nhân sự, tuyển
     * dụng, giáo viên và lương là của họ, nên root không tắt được.
     *
     * <p>WHY lưu thật vào {@code delegated_capabilities} thay vì để {@code DelegationGuard} coi
     * như bật: claim JWT {@code delegatedCaps}, menu/route ở FE và mọi chỗ gọi
     * {@code isDelegated} đều đọc tập đã lưu. Lưu thật thì cả hệ thống thấy cùng một sự thật,
     * không phải dạy từng nơi một luật ngoại lệ.</p>
     *
     * <p>Tiền (STK, cổng thanh toán) KHÔNG nằm ở đây: nhượng quyền hay cho thuê đều có thể thu
     * chung qua root theo hợp đồng (§11.3 luật 3) — việc đó làm ở P4.3.</p>
     */
    public static List<DelegatedCapability> thirdPartyLocked() {
        return List.of(MANAGE_STAFF, MANAGE_RECRUITMENT, MANAGE_TEACHERS, PREPARE_BRANCH_PAYROLL);
    }

    /**
     * Công tắc KHÔNG BAO GIỜ có hiệu lực ở khu tự vận hành của tổ hợp (P4.3, §11.3 luật 2: "khu
     * tự vận hành không cầm tiền — không STK, cổng thanh toán, hoa hồng, đối soát hay chuẩn bị
     * lương"). Tiền của khu về tổ hợp, người của khu do tổ hợp trả lương.
     */
    public static List<DelegatedCapability> notForSelfOperatedZone() {
        return List.of(MANAGE_BANK_ACCOUNTS, MANAGE_PAYMENT_PROVIDER, PREPARE_BRANCH_PAYROLL);
    }

    /**
     * Mặc định của chi nhánh NHƯỢNG QUYỀN (CENTER + THIRD_PARTY, §11.3 luật 3): tự thu bằng STK +
     * cổng riêng. Không khoá — root tắt đi là thu chung qua trụ sở. Khu cho thuê thì mặc định thu
     * chung nên không bật sẵn.
     */
    public static List<DelegatedCapability> franchiseMoneyDefaults() {
        return List.of(MANAGE_BANK_ACCOUNTS, MANAGE_PAYMENT_PROVIDER);
    }

    private final String label;

    DelegatedCapability(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
