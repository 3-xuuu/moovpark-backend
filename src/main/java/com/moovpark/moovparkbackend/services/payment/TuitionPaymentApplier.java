package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;

/**
 * Strategy áp 1 giao dịch cổng ĐÃ VERIFY chữ ký vào đúng nghiệp vụ nguồn
 * (Registration, GuestOrder...) — mirror {@link TuitionPaymentGateway}: thêm
 * nguồn mới chỉ cần {@code @Component implements} interface này, KHÔNG sửa
 * {@link TuitionPaymentApplyDispatcher}.
 *
 * <p>WHY method tên trùng {@code applyOnlinePayment} với
 * {@code RegistrationService.applyOnlinePayment} (không phải 1 method
 * riêng gọi lồng vào)? — Nếu tách riêng, {@code RegistrationServiceImpl} sẽ
 * phải tự gọi {@code this.applyOnlinePayment(...)} bên trong 1 method mới
 * (self-invocation) — lệch khỏi Spring proxy nên {@code @Transactional} trên
 * method gốc không còn là entry point thật. Trùng chữ ký cho phép 1 method
 * {@code @Transactional} DUY NHẤT thoả mãn cả 2 interface cùng lúc.</p>
 */
public interface TuitionPaymentApplier {

    TuitionPaymentSourceType sourceType();

    /**
     * @return true nếu đã áp dụng (hoặc đã PAID từ trước — idempotent);
     *         false nếu intent không hợp lệ để áp — caller tự quyết log mức nào.
     */
    boolean applyOnlinePayment(Long intentId, long paidAmount, String transactionId, String provider);
}
