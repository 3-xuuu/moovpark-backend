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
 * WHY chưa thêm EVENT_REGISTRATION?
 * -> Chưa có code nào dùng tới — thêm enum value trước khi có
 *    gateway/service thật là dead code không test được (EventRegistration
 *    hiện vẫn duyệt tay, xem PAYMENT_PLAN.md).
 */
public enum TuitionPaymentSourceType {
    REGISTRATION,
    GUEST_ORDER
}
