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
                              Integer maxDiscountPercentForStaff) {

    public static final Set<StaffRole> CONFIGURABLE_ROLES = Set.of(StaffRole.RECEPTION, StaffRole.ACCOUNTANT);

    /** Hành vi trước đợt B: lễ tân duyệt ở quầy, kế toán đối chiếu sổ. */
    public static final List<StaffRole> DEFAULT_CONFIRM_ROLES = List.of(StaffRole.RECEPTION, StaffRole.ACCOUNTANT);

    public static final int DEFAULT_MAX_FREE_SESSIONS_PER_STAFF = 5;
    public static final int DEFAULT_MAX_DISCOUNT_PERCENT_FOR_STAFF = 20;

    public static FinanceSettings defaults() {
        return new FinanceSettings(DEFAULT_CONFIRM_ROLES, DEFAULT_MAX_FREE_SESSIONS_PER_STAFF,
                DEFAULT_MAX_DISCOUNT_PERCENT_FOR_STAFF);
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
