package com.moovpark.moovparkbackend.models.enums;

/**
 * Cách tính tiền của {@code TuitionPlan}/{@code TuitionCharge} — xem
 * docs/TUITION_PLAN.md §3.2 điểm 4.
 *
 * WHY chưa có MONTHLY (học phí theo tháng)?
 * -> Kéo theo cả cỗ máy: cron sinh charge mỗi tháng, prorate khi vào lớp
 *    giữa tháng, dừng khi HS nghỉ, idempotency cho mỗi kỳ — chưa có yêu cầu
 *    làm, thêm value trước khi có generator thật là dead code không test
 *    được (cùng nguyên tắc {@link TuitionPaymentSourceType}).
 */
public enum TuitionChargeType {
    /** Giá trọn gói, không phụ thuộc số buổi — {@code TuitionPlan.price}. */
    ONE_TIME,
    /** Giá/buổi × số buổi — {@code TuitionPlan.pricePerSession × sessions}. */
    PER_SESSION
}
