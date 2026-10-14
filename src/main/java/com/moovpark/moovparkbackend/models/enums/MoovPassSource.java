package com.moovpark.moovparkbackend.models.enums;

/**
 * Nguồn phát sinh MoovPassKey — phân biệt doanh thu (revenue attribution).
 * <p>
 * <b>WHY:</b> Pass có thể được issue từ 2 luồng khác nhau với ý nghĩa kế toán
 * hoàn toàn khác nhau:
 * <ul>
 *   <li>{@code STANDALONE_PURCHASE}: Khách mua pass rời (Entry / Day / Session
 *       pass lẻ) → ghi nhận DOANH THU MOOVPASS cho Complex (cha).</li>
 *   <li>{@code BUNDLED_REGISTRATION}: Pass auto-issue khi RegistrationRequest
 *       chuyển sang CONFIRMED → KHÔNG ghi doanh thu riêng (đã gộp trong học
 *       phí), {@code issuePrice = 0}. Pass này luôn có {@code registrationRequestId}
 *       trỏ về Registration gốc để truy ngược.</li>
 * </ul>
 * Filter revenue report bằng {@code WHERE source = 'STANDALONE_PURCHASE'} để
 * loại sạch bundled pass, tránh double-count với học phí.
 */
public enum MoovPassSource {
    STANDALONE_PURCHASE,
    BUNDLED_REGISTRATION,
    /** Free one-time entry pass issued for a scheduled trial. Never counts as MoovPass revenue. */
    TRIAL_BOOKING
}
