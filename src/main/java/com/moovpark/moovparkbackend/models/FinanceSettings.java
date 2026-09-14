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
 */
public record FinanceSettings(List<StaffRole> confirmRoles) {

    public static final Set<StaffRole> CONFIGURABLE_ROLES = Set.of(StaffRole.RECEPTION, StaffRole.ACCOUNTANT);

    /** Hành vi trước đợt B: lễ tân duyệt ở quầy, kế toán đối chiếu sổ. */
    public static final List<StaffRole> DEFAULT_CONFIRM_ROLES = List.of(StaffRole.RECEPTION, StaffRole.ACCOUNTANT);

    public static FinanceSettings defaults() {
        return new FinanceSettings(DEFAULT_CONFIRM_ROLES);
    }

    /** List hiệu lực — null (chưa cấu hình) → mặc định; rỗng = chỉ chủ mới được xác nhận. */
    public List<StaffRole> effectiveConfirmRoles() {
        return confirmRoles == null ? DEFAULT_CONFIRM_ROLES : confirmRoles;
    }
}
