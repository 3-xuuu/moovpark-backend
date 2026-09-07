package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời {@code ManualPaymentProof} — xem migration V20260907_03.
 *
 * <pre>
 * PENDING ──confirm──▶ CONFIRMED
 *    └──reject──▶ REJECTED (phụ huynh nộp lại được — không chặn submit mới)
 * </pre>
 */
public enum ManualPaymentProofStatus {
    /** Vừa nộp ảnh — chờ staff đối chiếu với sao kê ngân hàng. */
    PENDING,
    /** Staff đã xác nhận đã nhận tiền — side-effect đã áp (cộng buổi/settle charge). */
    CONFIRMED,
    /** Staff từ chối (ảnh mờ, sai số tiền, không tìm thấy giao dịch...). */
    REJECTED
}
