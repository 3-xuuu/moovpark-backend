package com.moovpark.moovparkbackend.models.enums;

/** Trạng thái một suất "Lên trang chủ" (V216). */
public enum TalentHomeSlotStatus {
    /** Đang xếp hàng chờ suất trống; chưa trừ Credits. */
    WAITING,
    /** Đang chiếm một trong số suất trang chủ; đã trừ Credits. */
    ACTIVE,
    /** Hết 7 ngày. */
    ENDED,
    /** Người mua huỷ khi đang chờ, hoặc bị bỏ khỏi hàng (tin không còn đủ điều kiện, thiếu Credits). */
    CANCELLED
}
