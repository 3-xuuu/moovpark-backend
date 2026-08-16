package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;

import java.time.LocalDateTime;

/**
 * TransactionQueryable — capability "đối soát chủ động" (querydr).
 *
 * WHY interface RIÊNG thay vì nhét vào PaymentGateway?
 * -> Interface Segregation Principle. Không phải gateway nào cũng có API query
 *    server-to-server (Stripe đối soát qua retrieve session, cơ chế khác hẳn).
 *    Bắt Stripe implement queryTransaction() = ép phụ thuộc thừa. Gateway nào
 *    hỗ trợ thì implements thêm interface này (hiện tại: VnPayGateway).
 *
 * Use-case: IPN có thể không tới (mạng lỗi, server down đúng lúc callback).
 *           Đây là cơ chế BE chủ động hỏi VNPAY "đơn này kết cục thế nào?" để
 *           không bị treo invoice ở PENDING khi user đã trả tiền.
 */
public interface TransactionQueryable {

    /**
     * Truy vấn kết quả 1 giao dịch tại cổng (VNPAY: vnp_Command=querydr;
     * Stripe: Session.retrieve theo providerOrderRef — Stripe KHÔNG có API tra
     * cứu session theo orderId nội bộ, xem StripeGateway.queryTransaction).
     *
     * @param orderId          mã đơn nội bộ (vnp_TxnRef cho VNPAY)
     * @param originalTxnDate  thời điểm tạo giao dịch gốc (VNPAY: cho vnp_TransactionDate; Stripe: ignore)
     * @param clientIp         IP server gọi (null → gateway tự fallback loopback; Stripe: ignore)
     * @param providerOrderRef ID phía provider snapshot lúc checkout (PaymentInitResult.providerOrderRef,
     *                         xem InvoiceSubscription.stripeSessionId) — VNPAY: ignore vì orderId đã đủ.
     *                         Null nếu invoice tạo trước khi field này tồn tại → gateway trả INVALID.
     * @return PaymentVerification đã normalize — outcome INVALID nghĩa là "chưa
     *         xác định được, GIỮ NGUYÊN trạng thái invoice" (an toàn).
     */
    PaymentVerification queryTransaction(String orderId, LocalDateTime originalTxnDate, String clientIp,
                                          String providerOrderRef);
}
