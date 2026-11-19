package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Hub "Thu tiền" (docs/COLLECTION_HUB_PLAN.md đợt C): 2 màn đọc phía staff.
 *
 * <ul>
 *   <li><b>Khoản phải thu</b> = {@code tuition_charges} — học phí đang chờ / quá hạn / đã trả.</li>
 *   <li><b>Giao dịch</b> = mọi LẦN CỐ GẮNG trả tiền (link online + ảnh chuyển khoản tay),
 *       đủ trạng thái — khác Invoices (chỉ tiền ĐÃ thu, là chứng từ).</li>
 * </ul>
 */
public class CollectionHubResponses {

    /** 1 khoản học phí. {@code overdue} dẫn xuất (DUE và dueDate < hôm nay) — không lưu. */
    public record ReceivableItem(
            Integer id,
            Integer partnerId,
            String branchName,
            Integer registrationRequestId,
            Integer studentId,
            String studentName,
            Integer parentId,
            String parentName,
            String className,
            String planName,
            Integer sessions,
            BigDecimal baseAmount,
            BigDecimal discountAmount,
            BigDecimal totalAmount,
            String currencyCode,
            LocalDate dueDate,
            /** DRAFT | DUE | PAID | CANCELLED */
            String status,
            boolean overdue,
            /** TC-E-04: whole days past dueDate; 0 when not overdue. */
            long agingDays,
            /** CURRENT | 1-30 | 31-60 | 61-90 | 90+ */
            String agingBucket,
            LocalDateTime paidAt,
            Integer invoiceId,
            LocalDateTime createdAt,
            /** Đang có ảnh chuyển khoản chờ duyệt cho khoản này. */
            boolean pendingProof,
            /** Đang có link online chưa hết hạn. */
            boolean pendingIntent
    ) {}

    /** Tổng theo scope (không theo filter) — 3 ô số trên đầu trang. */
    public record ReceivableSummary(
            long dueCount, BigDecimal dueTotal,
            long overdueCount, BigDecimal overdueTotal,
            long paidCount, BigDecimal paidTotal,
            /** TC-E-04: overdue totals split into standard receivable aging buckets. */
            BigDecimal aging1To30, BigDecimal aging31To60, BigDecimal aging61To90, BigDecimal aging90Plus,
            String currencyCode
    ) {}

    public record ReceivablePage(
            List<ReceivableItem> items, int page, int size, long totalElements, int totalPages,
            ReceivableSummary summary
    ) {}

    /**
     * 1 lần cố gắng trả tiền.
     *
     * @param kind   ONLINE (tuition_payment_intents) | MANUAL (manual_payment_proofs)
     * @param method PAYOS | VNPAY | STRIPE | BANK_TRANSFER
     * @param status PENDING | SUCCEEDED | FAILED | EXPIRED | CANCELLED | REJECTED — chuẩn hoá
     *               từ 2 state machine khác nhau để 1 bảng lọc được
     */
    public record TransactionItem(
            String kind,
            Long id,
            String sourceType,
            Integer sourceRefId,
            String sourceLabel,
            Integer partnerId,
            String branchName,
            String studentName,
            String parentName,
            BigDecimal amount,
            String currencyCode,
            String method,
            String status,
            /** Mã GD cổng (paidTransactionId) hoặc mã PH khai (transferRef). */
            String reference,
            String proofUrl,
            String note,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record TransactionPage(
            List<TransactionItem> items, int page, int size, long totalElements, int totalPages
    ) {}
}
