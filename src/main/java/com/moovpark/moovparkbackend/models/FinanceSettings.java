package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.StaffRole;

import java.util.List;
import java.util.Set;

/**
 * FinanceSettings — JSON cột {@code partners.finance_settings} (V20260914_02),
 * chỉ có nghĩa ở ROOT (CENTER/COMPLEX); zone đọc theo root.
 *
 * @param confirmRoles StaffRole được bấm "đã nhận tiền" (proof / confirm-invoice /
 *                     guest / event có giá / nạp buổi có thu). Chủ trung tâm và chủ
 *                     chi nhánh luôn được, không nằm trong list. Chỉ nhận
 *                     {@link #CONFIGURABLE_ROLES} — SALES bị chặn cứng (tách vai,
 *                     xem PartnerRegistrationController.assertCanSettlePayments),
 *                     ACADEMIC/HR/GATE_SCANNER không có việc gì với tiền.
 * @param maxFreeSessionsPerStaff ROLE-AUDIT P0-10 (Đợt D, 22/09/2026): số buổi tối đa
 *                     nhân viên (không phải chủ) được nạp MIỄN PHÍ trong 1 lần —
 *                     vượt → chỉ CENTER/COMPLEX/PARTNER (nếu có uỷ quyền MANAGE_MOOVPASS)
 *                     làm được. Mức tạm 5, lưu theo tenant để root tự chỉnh sau (hiện
 *                     chưa có endpoint cập nhật riêng — thêm khi cần).
 * @param maxDiscountPercentForStaff ROLE-AUDIT P0-11 (Đợt D, 22/09/2026): % giảm giá
 *                     tối đa nhân viên được áp trên MỌI đường giảm giá học phí/MoovPass
 *                     — vượt → chỉ chủ. Mức tạm 20, cùng cơ chế lưu như trên.
 */
public record FinanceSettings(List<StaffRole> confirmRoles, Integer maxFreeSessionsPerStaff,
                              Integer maxDiscountPercentForStaff, SellerProfile sellerProfile) {

    public record SellerProfile(String legalName, String taxCode, String address, String phone,
                                String email, String receiptFooter) {}

    /** Keeps old JSON/tests source compatible. */
    public FinanceSettings(List<StaffRole> confirmRoles, Integer maxFreeSessionsPerStaff,
                           Integer maxDiscountPercentForStaff) {
        this(confirmRoles, maxFreeSessionsPerStaff, maxDiscountPercentForStaff, null);
    }

    public static final Set<StaffRole> CONFIGURABLE_ROLES = Set.of(StaffRole.RECEPTION, StaffRole.ACCOUNTANT);

    /**
     * ROLE-AUDIT P1-12 (Đợt E MỤC 4, 23/09/2026): CHỈ RECEPTION — kế toán mặc định chỉ
     * đối chiếu sổ (soát), không tự xác nhận đã nhận tiền (tách vai trò/SoD: người ghi
     * sổ không nên cũng là người xác nhận khoản thu). Trước đó mặc định gồm cả
     * ACCOUNTANT — đối chiếu prod (23/09/2026): toàn bộ 18 tenant active đều đang ở
     * mặc định (0 tenant tự cấu hình confirmRoles), nên đổi mặc định ảnh hưởng NGAY tới
     * hành vi thật, không phải lý thuyết. Root nào thật sự cần kế toán xác nhận vẫn tự
     * bật lại qua chính {@code PUT /api/partner/finance-settings} — không cần thay đổi
     * backend nào khác, tự phục vụ.
     */
    public static final List<StaffRole> DEFAULT_CONFIRM_ROLES = List.of(StaffRole.RECEPTION);

    public static final int DEFAULT_MAX_FREE_SESSIONS_PER_STAFF = 5;
    public static final int DEFAULT_MAX_DISCOUNT_PERCENT_FOR_STAFF = 20;

    public static FinanceSettings defaults() {
        return new FinanceSettings(DEFAULT_CONFIRM_ROLES, DEFAULT_MAX_FREE_SESSIONS_PER_STAFF,
                DEFAULT_MAX_DISCOUNT_PERCENT_FOR_STAFF, null);
    }

    /** List hiệu lực — null (chưa cấu hình) → mặc định; rỗng = chỉ chủ mới được xác nhận. */
    public List<StaffRole> effectiveConfirmRoles() {
        return confirmRoles == null ? DEFAULT_CONFIRM_ROLES : confirmRoles;
    }

    /** Trần buổi miễn phí hiệu lực — null (chưa cấu hình) → mặc định 5. */
    public int effectiveMaxFreeSessionsPerStaff() {
        return maxFreeSessionsPerStaff == null ? DEFAULT_MAX_FREE_SESSIONS_PER_STAFF : maxFreeSessionsPerStaff;
    }

    /** Trần % giảm giá hiệu lực — null (chưa cấu hình) → mặc định 20. */
    public int effectiveMaxDiscountPercentForStaff() {
        return maxDiscountPercentForStaff == null ? DEFAULT_MAX_DISCOUNT_PERCENT_FOR_STAFF : maxDiscountPercentForStaff;
    }
}
