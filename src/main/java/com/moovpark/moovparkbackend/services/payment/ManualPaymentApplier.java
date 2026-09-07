package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.ManualPaymentProof;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;

/**
 * Strategy áp 1 {@link ManualPaymentProof} ĐÃ ĐƯỢC STAFF DUYỆT vào đúng
 * nghiệp vụ nguồn (TuitionCharge, MoovPassTopUpRequest...) — mirror
 * {@link TuitionPaymentApplier}: thêm nguồn mới chỉ cần {@code @Component
 * implements} interface này, KHÔNG sửa {@code ManualPaymentApplyDispatcher}.
 *
 * <p><b>WHY interface RIÊNG, không tái dùng {@code TuitionPaymentApplier}?</b>
 * Chữ ký của {@code TuitionPaymentApplier.applyOnlinePayment} nhận
 * {@code (intentId, paidAmount, transactionId, provider)} — thiết kế quanh
 * một giao dịch CỔNG THẬT đã verify chữ ký, so khớp qua
 * {@code TuitionPaymentGateway.toVendorAmount}. Luồng tay không có "cổng" nào
 * để so khớp — bằng chứng là chính con mắt của staff đối chiếu ảnh với sao kê
 * ngân hàng, KHÔNG phải một vendor trả webhook. Ép chung 1 interface sẽ phải
 * giả một {@code TuitionPaymentProvider.MANUAL} không có gateway bean thật,
 * vỡ ngay {@code TuitionPaymentGatewayResolver}.</p>
 */
public interface ManualPaymentApplier {

    TuitionPaymentSourceType sourceType();

    /**
     * @return true nếu đã áp dụng (hoặc đã CONFIRMED từ trước — idempotent);
     *         false nếu nguồn không hợp lệ để áp — caller tự quyết log mức nào.
     */
    boolean applyManualPayment(Integer sourceRefId, ManualPaymentProof proof);
}
