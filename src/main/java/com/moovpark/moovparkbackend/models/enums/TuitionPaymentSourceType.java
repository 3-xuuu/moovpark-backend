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
 * - MOOVPASS_TOPUP → sourceRefId = moov_pass_topup_requests.id (Pha 3 — phụ
 *   huynh XIN nạp thêm buổi vào thẻ Session Pass đang có, staff DUYỆT (chốt số
 *   buổi + giảm giá nếu có) mới mở đường trả tiền. KHÔNG phải
 *   moov_pass_keys.id — request là nơi chốt giá lúc staff duyệt, key chỉ là
 *   nơi cộng buổi sau khi đã trả xong. Trước đó {@code topUpSessions} chỉ
 *   staff bấm được và số tiền gõ tay; giá giờ lấy từ
 *   {@code center_key_configs.price_per_session} nên phụ huynh xin được, staff
 *   không phải gõ tay số tiền nữa — nhưng vẫn phải duyệt trước khi thu tiền.
 *   Số buổi CỘNG VÀO THẺ lấy từ {@code MoovPassTopUpRequest.approvedSessions}
 *   (chốt lúc duyệt), KHÔNG suy lại từ số tiền lúc webhook về.
 *
 * - POINT_TOPUP → sourceRefId = point_topups.id (ví điểm W2,
 *   docs/WALLET_POINTS_PLAN.md §4.1) — phụ huynh / giáo viên mua gói điểm của
 *   tổ hợp. Merchant luôn là ROOT (tiền nạp về tổ hợp, §3.3 luật 2). Hoá đơn
 *   sinh ra là chứng từ thu, KHÔNG vào doanh thu (§3.3 luật 5).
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
    MOOVPASS_TOPUP,
    POINT_TOPUP
}
