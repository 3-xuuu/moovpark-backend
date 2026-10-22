package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại dòng sổ điểm ({@code point_ledger.entry_type}). {@code ref_id} đổi nghĩa theo loại, cùng
 * cách {@code revenue_ledger.source_ref_id}:
 *
 * <ul>
 *   <li>{@link #TOPUP} — nạp điểm (điểm nạp, có thể kèm điểm thưởng của gói). ref = lần nạp (W2).</li>
 *   <li>{@link #BONUS_GRANT} — chủ tổ hợp tặng điểm thưởng (khuyến mãi, bồi thường).</li>
 *   <li>{@link #REDEEM} — tiêu điểm tại quầy. ref = đơn tiêu điểm (W3).</li>
 *   <li>{@link #REDEEM_VOID} — huỷ đơn tiêu điểm, trả điểm lại ví. ref = đơn đã huỷ (W3).</li>
 *   <li>{@link #REFUND} — hoàn tiền điểm nạp chưa tiêu (Q5).</li>
 *   <li>{@link #BONUS_EXPIRE} — lô điểm thưởng hết hạn.</li>
 *   <li>{@link #ADJUST} — chủ tổ hợp / kế toán sửa sai, bắt buộc lý do.</li>
 *   <li>{@link #TOPUP_VOID} — huỷ lần nạp nhầm: trừ lại điểm của lần nạp. ref = lần nạp (§7.17).</li>
 *   <li>{@link #STAFF_GRANT} — điểm phúc lợi tháng của giáo viên (điểm thưởng, §7.17).</li>
 * </ul>
 */
public enum PointLedgerEntryType {
    TOPUP,
    BONUS_GRANT,
    REDEEM,
    REDEEM_VOID,
    REFUND,
    BONUS_EXPIRE,
    ADJUST,
    TOPUP_VOID,
    STAFF_GRANT,
    /** Legacy withdrawal points moved into the student's tuition credit account. ref = topup id. */
    CREDIT_MIGRATION
}
