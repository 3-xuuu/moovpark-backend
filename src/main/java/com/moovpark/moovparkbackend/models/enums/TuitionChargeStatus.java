package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời {@code TuitionCharge} — xem docs/TUITION_PLAN.md §3.2 điểm 2-3.
 *
 * WHY KHÔNG có OVERDUE?
 * -> Hàm dẫn xuất: {@code dueDate < now() && status == DUE}. Lưu thành
 *    trạng thái cần cron lật row + row sai giữa 2 nhịp cron. Mirror
 *    {@code MoovPassKey.revokedAt} là timestamp (hành vi có chủ đích), còn
 *    "expired" thì tính, không lưu.
 *
 * WHY KHÔNG có PAYMENT_PENDING?
 * -> Cũng dẫn xuất: tồn tại {@code TuitionPaymentIntent} PENDING chưa hết
 *    hạn trỏ tới charge này. Mỗi lần tạo link = 1 intent MỚI (PayOS từ chối
 *    orderCode trùng) → 1 charge có N intent, lưu trạng thái riêng sẽ kẹt
 *    khi PH bỏ dở checkout hoặc link hết hạn.
 */
public enum TuitionChargeStatus {
    /** Vừa tạo, chưa công bố cho phụ huynh (chỗ trống cho luồng duyệt nhiều bước sau này). */
    DRAFT,
    /** Đang chờ phụ huynh trả — app hiện badge. */
    DUE,
    /** Đã thu xong (tay hoặc cổng) — Invoice đã tạo. */
    PAID,
    /** Huỷ — registration bị từ chối/huỷ trước khi thu tiền. */
    CANCELLED
}
