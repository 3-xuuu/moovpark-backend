package com.moovpark.moovparkbackend.models.enums;

/** Loại bút toán của sổ buổi học (V50, docs/VONG_DOI_HOC_VIEN_PLAN.md §3.5). */
public enum LedgerEntryType {
    /** (+) Thu tiền / nạp thêm buổi. */
    PURCHASE,
    /** (−) Có mặt hoặc đi muộn. */
    CONSUME,
    /** (+) Sửa điểm danh từ "tiêu buổi" về "không tiêu". */
    CONSUME_REVERSAL,
    /** (−) Vắng không phép, khi chính sách tính buổi. */
    ABSENCE_CHARGED,
    /** (−) Mất buổi (hết hạn quyền học bù, buổi dư cuối khoá, nghỉ học). */
    FORFEIT,
    /** (±) Chỉnh tay, bắt buộc lý do. */
    ADJUST,
    TRANSFER_OUT,
    TRANSFER_IN;

    /** Bút toán thuộc cơ chế "mỗi (học viên, buổi) tiêu tối đa một buổi". */
    public boolean isPerSession() {
        return this == CONSUME || this == CONSUME_REVERSAL || this == ABSENCE_CHARGED;
    }
}
