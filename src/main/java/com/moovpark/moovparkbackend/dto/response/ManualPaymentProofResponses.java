package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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
            PaymentSenderResponse sender,

            // ── Đợt B (COLLECTION_HUB_PLAN): màn duyệt 1 dòng đủ PH / HV / lớp / chi nhánh ──
            /** Tên PH trên hệ thống (khác senderName = chủ TK gửi). */
            String parentName,
            String studentName,
            String className,
            /** Partner sở hữu NGUỒN (charge/top-up) — zone hoặc root. */
            Integer branchPartnerId,
            String branchName,
            /** Tên staff đã duyệt/từ chối; null khi còn PENDING. */
            String reviewedByName
    ) {}

    /**
     * STK để PH chuyển vào cho 1 KHOẢN cụ thể (đợt D) — mirror BankAccountDetail + 2 field:
     *
     * @param transferContent mã đối chiếu HP/NB/DK — PH ghi vào nội dung CK; app prefill vào
     *                        ô "mã GD" lúc nộp ảnh
     * @param dynamicQr       true = qrCodeUrl là VietQR động (đã khoá số tiền + nội dung);
     *                        false = ảnh QR tĩnh tenant upload (non-VND hoặc thiếu bankBin)
     */
    public record PaymentBankOption(
            int index,
            String id,
            String bankAccountNumber,
            String bankName,
            String accountHolder,
            String qrCodeUrl,
            boolean active,
            String bankBin,
            String transferContent,
            boolean dynamicQr
    ) {}

    /** Trang hàng chờ/lịch sử phía staff — mirror PartnerInvoicePage. */
    public record ProofPage(
            List<ProofSummary> items,
            int page,
            int size,
            long totalElements,
            int totalPages,
            /** Đếm PENDING trong scope (badge tab) — độc lập filter status/q. */
            long pendingCount
    ) {}
}
