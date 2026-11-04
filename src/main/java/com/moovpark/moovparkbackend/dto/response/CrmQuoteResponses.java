package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.CrmBillingCycle;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteApprovalDecision;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteApprovalLevel;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Phản hồi báo giá (Phase D). */
public final class CrmQuoteResponses {

    private CrmQuoteResponses() {
    }

    public record QuoteView(
            Integer id, Integer dealId, String quoteNo, String dealName, String accountName, String contactName,
            String country, String currency,
            BigDecimal discountPct, BigDecimal subtotal, BigDecimal total, String note, LocalDate validUntil,
            CrmQuoteStatus status, Integer revision, Integer createdBy, LocalDateTime sentAt, LocalDateTime acceptedAt,
            LocalDateTime rejectedAt, LocalDateTime expiredAt, LocalDateTime createdAt, LocalDateTime updatedAt,
            boolean canDecideL1, boolean canDecideL2) {}

    public record QuoteLineView(
            Long id, Integer planId, String planCode, String planName, CrmBillingCycle billingCycle,
            Integer quantity, BigDecimal unitPrice, BigDecimal lineTotal) {}

    public record QuoteApprovalView(
            CrmQuoteApprovalLevel level, Integer approverUserId, CrmQuoteApprovalDecision decision,
            String reason, Integer revision, BigDecimal discountPct, BigDecimal subtotal, BigDecimal total,
            LocalDateTime decidedAt) {}

    public record QuoteDetail(QuoteView quote, List<QuoteLineView> lines, List<QuoteApprovalView> approvals) {}

    public record QuotePage(List<QuoteView> items, long total, int page, int size) {}

    /** Link ký để gửi khách và token đi kèm (web cần token để dựng nút chấp nhận/từ chối). */
    public record QuoteSendResult(String publicUrl, String token) {}

    /**
     * Bản công khai: KHÔNG có id deal, người tạo, lịch sử duyệt hay dữ liệu khách. Chỉ đủ để khách xem và quyết định.
     */
    public record PublicQuoteView(
            String quoteNo, String country, String currency, BigDecimal discountPct,
            BigDecimal subtotal, BigDecimal total, String note, LocalDate validUntil, CrmQuoteStatus status,
            List<PublicQuoteLineView> lines) {}

    /** Dòng công khai không lộ id dòng nội bộ hay plan_id; chỉ dữ liệu khách cần đọc. */
    public record PublicQuoteLineView(
            String planCode, String planName, CrmBillingCycle billingCycle,
            Integer quantity, BigDecimal unitPrice, BigDecimal lineTotal) {}

    public record DiscountPolicyView(
            Integer id, String country, Integer planId, BigDecimal repMaxPct, BigDecimal managerMaxPct,
            LocalDateTime updatedAt) {}

    /** Một dòng catalog cho form báo giá; mỗi gói có thể có 2 dòng MONTHLY/YEARLY. */
    public record PlanOptionView(
            Integer planId, String code, String name, CrmBillingCycle billingCycle,
            BigDecimal unitPrice, String currency, LocalDateTime validFrom, LocalDateTime validTo) {}
}
