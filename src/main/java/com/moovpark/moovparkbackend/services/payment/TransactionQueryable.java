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
     * Truy vấn kết quả 1 giao dịch tại cổng (vnp_Command=querydr).
     *
     * @param orderId          mã đơn nội bộ (vnp_TxnRef)
     * @param originalTxnDate  thời điểm tạo giao dịch gốc (cho vnp_TransactionDate)
     * @param clientIp         IP server gọi (null → gateway tự fallback loopback)
     * @return PaymentVerification đã normalize — outcome INVALID nghĩa là "chưa
     *         xác định được, GIỮ NGUYÊN trạng thái invoice" (an toàn).
     */
    PaymentVerification queryTransaction(String orderId, LocalDateTime originalTxnDate, String clientIp);
}
