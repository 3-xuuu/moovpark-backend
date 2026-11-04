package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời báo giá (Phase D).
 *
 * <pre>
 * DRAFT → PENDING_L1 → PENDING_L2 → APPROVED → SENT → ACCEPTED
 *              │             │           │        └→ REJECTED / EXPIRED
 *              └→ REJECTED   └→ REJECTED
 * </pre>
 *
 * <p>DRAFT được sửa. Báo giá APPROVED bị sửa thì quay lại DRAFT (phải duyệt lại). PENDING không sửa được: người duyệt
 * đang xem một con số, đổi số giữa lúc duyệt là duyệt nhầm. Lưu theo tên nên thêm trạng thái không đổi dữ liệu cũ.</p>
 */
public enum CrmQuoteStatus {
    DRAFT,
    PENDING_L1,
    PENDING_L2,
    APPROVED,
    SENT,
    ACCEPTED,
    REJECTED,
    EXPIRED;

    public boolean pending() {
        return this == PENDING_L1 || this == PENDING_L2;
    }
}
