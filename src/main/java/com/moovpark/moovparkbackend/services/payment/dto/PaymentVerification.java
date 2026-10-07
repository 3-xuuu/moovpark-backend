package com.moovpark.moovparkbackend.services.payment.dto;

/**
 * Kết quả verify callback/IPN đã normalize cross-gateway.
 *
 * WHY normalize cross-gateway?
 * -> VNPAY trả responseCode "00"/"24"/..., Stripe trả status "complete"/"expired"...
 *    Service business KHÔNG nên biết format từng gateway. Gateway map raw → enum,
 *    business chỉ switch trên Outcome → dễ thêm gateway mới (DragonPay, Momo).
 *
 * @param outcome        Kết quả normalized (SUCCESS/CANCELLED/FAILED/INVALID)
 * @param orderId        Order ID nội bộ (đã extract sẵn từ provider payload)
 * @param transactionId  ID giao dịch phía gateway (đối soát, refund sau này)
 * @param paidAmount     Số tiền user thực trả (để compare với invoice)
 * @param rawCode        Mã raw từ gateway, log để debug (vd "00", "24", "expired")
 * @param message        Mô tả human-readable (đã có thì khỏi tự xào lại ở caller)
 */
public record PaymentVerification(
        Outcome outcome,
        String orderId,
        String transactionId,
        Long paidAmount,
        String rawCode,
        String message
) {
    public enum Outcome {
        /** Thanh toán thành công, signature valid, amount khớp ở gateway-side */
        SUCCESS,
        /** User chủ động hủy ở gateway */
        CANCELLED,
        /** Gateway báo fail (card declined, timeout, expired session...) */
        FAILED,
        /** Signature sai, thiếu param, không phải đơn hàng hợp lệ → tampering hoặc bug */
        INVALID
    }

    public boolean isSuccess() { return outcome == Outcome.SUCCESS; }

    // ── Factory helpers giúp gateway impl gọn hơn ─────────────────────────────
    public static PaymentVerification success(String orderId, String txnId, long amount, String code) {
        return new PaymentVerification(Outcome.SUCCESS, orderId, txnId, amount, code, "Payment successful");
    }
    public static PaymentVerification cancelled(String orderId, String code) {
        return new PaymentVerification(Outcome.CANCELLED, orderId, null, null, code, "User cancelled");
    }
    public static PaymentVerification failed(String orderId, String code, String msg) {
        return new PaymentVerification(Outcome.FAILED, orderId, null, null, code, msg);
    }
    public static PaymentVerification invalid(String msg) {
        return new PaymentVerification(Outcome.INVALID, null, null, null, null, msg);
    }
    /**
     * Cổng trả lời RÕ RÀNG là đơn chưa có kết cục (vd PayPal order CREATED). Vẫn là INVALID
     * (= giữ nguyên invoice) nhưng mang orderId + trạng thái gốc, để job đóng đơn bỏ dở
     * phân biệt được "khách chưa từng trả" với "lỗi mạng/không xác định".
     */
    public static PaymentVerification unresolved(String orderId, String code, String msg) {
        return new PaymentVerification(Outcome.INVALID, orderId, null, null, code, msg);
    }
}
