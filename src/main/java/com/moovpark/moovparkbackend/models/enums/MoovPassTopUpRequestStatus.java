package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời {@code MoovPassTopUpRequest} — xem migration V20260907_02.
 *
 * <pre>
 * PENDING ──approve──▶ APPROVED ──webhook đã trả──▶ PAID
 *    └──reject──▶ REJECTED
 * </pre>
 *
 * <p>WHY không có PAYMENT_PENDING? Cùng lý do đã ghi ở
 * {@code TuitionChargeStatus}: hàm dẫn xuất từ việc có tồn tại
 * {@code TuitionPaymentIntent} PENDING chưa hết hạn trỏ tới request này.</p>
 */
public enum MoovPassTopUpRequestStatus {
    /** Phụ huynh vừa xin — chưa có giá nào được chốt, đang chờ staff duyệt. */
    PENDING,
    /** Staff đã chốt số buổi + giá — phụ huynh có thể bấm trả. */
    APPROVED,
    /** Staff từ chối — terminal, phụ huynh xin lại được (tạo request mới). */
    REJECTED,
    /** Đã thu tiền qua cổng, đã cộng buổi vào thẻ — terminal. */
    PAID
}
