package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO cho luồng chuyển khoản tay khi trung tâm CHƯA connect cổng thanh toán
 * (PayOS/VNPAY/Stripe) — phụ huynh chuyển khoản + upload ảnh, staff duyệt.
 */
public class ManualPaymentProofResponses {

    /**
     * 1 dòng lịch sử/hàng chờ — dùng chung cho cả màn app phụ huynh (lịch sử
     * nộp) và màn admin (hàng chờ duyệt).
     *
     * @param sourceType   "TUITION_CHARGE" | "MOOVPASS_TOPUP" — app dùng để biết quay
     *                     lại đúng màn nào sau khi xử lý xong
     * @param sourceLabel  mô tả ngắn để staff không phải bấm vào mới biết là khoản gì
     *                     (vd "Học phí lớp Toán 6A" / "Nạp 8 buổi — thẻ #ABC123")
     * @param bankName          ngân hàng của STK phụ huynh đã chuyển vào — staff phải biết
     *                          mở sao kê tài khoản NÀO ra đối chiếu trước khi bấm duyệt
     * @param bankAccountNumber số tài khoản nhận tiền (snapshot lúc nộp, không đổi kể cả
     *                          sau này trung tâm sửa STK)
     */
    public record ProofSummary(
            Integer id,
            String sourceType,
            Integer sourceRefId,
            String sourceLabel,
            BigDecimal amount,
            String currencyCode,
            String proofUrl,
            String note,
            String status,
            String rejectReason,
            String bankName,
            String bankAccountNumber,
            LocalDateTime submittedAt,
            LocalDateTime reviewedAt,
            /** Người thực chuyển — PH tự khai, chưa xác thực. Null với proof cũ. */
            PaymentSenderResponse sender
    ) {}
}
