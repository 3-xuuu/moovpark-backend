package com.moovpark.moovparkbackend.models.enums;

/**
 * TuitionPaymentSourceType — nghiệp vụ nào sinh ra {@code TuitionPaymentIntent}
 * này, mirror pattern {@code RevenueLedger} (source_ref_id đổi ý nghĩa theo
 * source_type, KHÔNG có FK cứng ở tầng DB vì trỏ tới nhiều bảng khác nhau).
 *
 * - REGISTRATION → sourceRefId = registration_requests.id (học phí, xem
 *   RegistrationServiceImpl.createPaymentIntent).
 * - GUEST_ORDER → sourceRefId = guest_orders.id (vé khách vãng lai, xem
 *   GuestOrderServiceImpl.createPaymentIntent).
 *
 * - TUITION_CHARGE → sourceRefId = tuition_charges.id (Pha 2,
 *   docs/TUITION_PLAN.md — phụ huynh TỰ khởi tạo thanh toán cho khoản đã có
 *   giá qua TuitionPlan, khác REGISTRATION vốn staff gõ tay số tiền lúc tạo
 *   link). REGISTRATION giữ nguyên — có row thật ở prod trước khi
 *   TuitionPlan/TuitionCharge tồn tại, không đổi ngữ nghĩa dữ liệu cũ.
 *
 * - MOOVPASS_TOPUP → sourceRefId = moov_pass_keys.id (Pha 3 — phụ huynh TỰ nạp
 *   thêm buổi vào thẻ Session Pass đang có. Trước đó {@code topUpSessions} chỉ
 *   staff bấm được và số tiền gõ tay; giá giờ lấy từ
 *   {@code center_key_configs.price_per_session} nên phụ huynh tự mua được).
 *   Số buổi mua nằm ở {@code TuitionPaymentIntent.sessions} — KHÔNG suy lại từ
 *   số tiền lúc webhook về, vì giá có thể đã đổi giữa lúc tạo link và lúc trả.
 *
 * WHY chưa thêm EVENT_REGISTRATION?
 * -> Chưa có code nào dùng tới — thêm enum value trước khi có
 *    gateway/service thật là dead code không test được (EventRegistration
 *    hiện vẫn duyệt tay, xem PAYMENT_PLAN.md).
 */
public enum TuitionPaymentSourceType {
    REGISTRATION,
    GUEST_ORDER,
    TUITION_CHARGE,
    MOOVPASS_TOPUP
}
