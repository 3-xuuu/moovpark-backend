package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlatformFeeRule;
import com.moovpark.moovparkbackend.models.RoyaltyAdjustment;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class AdminRoyaltyResponses {

    /**
     * 1 partner ĐỦ ĐIỀU KIỆN có kỳ đối soát royalty — COMPLEX (MoovPark
     * Licensing) hoặc CENTER gói Hyper License (MoovOS Franchise).
     *
     * <p><b>WHY endpoint riêng thay vì tái dùng {@code /partners/admin/complexes}?</b>
     * Endpoint đó CHỈ trả COMPLEX nên nhánh Franchise (CENTER Hyper) không bao
     * giờ xuất hiện trong dropdown — admin phải tự đi tra partnerId rồi gõ tay
     * vào ô số, dễ gõ nhầm sang 1 CENTER thường. Danh sách ở đây lọc bằng ĐÚNG
     * {@code PlatformFeeCalculator.chargesPlatformFee} mà
     * {@code RoyaltyServiceImpl.getOrRefreshDraft} dùng để guard → những gì
     * dropdown cho chọn LUÔN tạo được period, không có khoảng lệch.</p>
     */
    public record RoyaltyEligiblePartnerView(
            Integer id,
            String name,
            String type,
            String planName,
            String country
    ) {
        public static RoyaltyEligiblePartnerView of(Partner p) {
            return new RoyaltyEligiblePartnerView(
                    p.getId(),
                    p.getName(),
                    p.getType() != null ? p.getType().name() : null,
                    p.getPlanName(),
                    p.getCountry()
            );
        }
    }

    public record FeeRuleView(
            Long id,
            Integer partnerId,
            BigDecimal feePercent,
            LocalDateTime validFrom,
            LocalDateTime validTo,
            boolean isActive,
            String note,
            Integer createdByUserId,
            LocalDateTime createdAt,
            boolean live
    ) {
        public static FeeRuleView of(PlatformFeeRule r, LocalDateTime now) {
            return new FeeRuleView(
                    r.getId(), r.getPartnerId(), r.getFeePercent(),
                    r.getValidFrom(), r.getValidTo(), Boolean.TRUE.equals(r.getIsActive()),
                    r.getNote(), r.getCreatedByUserId(), r.getCreatedAt(), r.isLiveAt(now)
            );
        }
    }

    public record PeriodView(
            Long id,
            Integer partnerId,
            String partnerName,
            String period,
            Long grossSnapshot,
            Long adjustmentTotal,
            BigDecimal feeRateSnapshot,
            Long feeAmount,
            String currency,
            String status,
            Integer closedByUserId,
            LocalDateTime closedAt,
            LocalDateTime collectedAt,
            String proofUrl,
            LocalDateTime createdAt,
            LocalDateTime reopenedAt,
            String reopenReason,
            Integer reopenedByUserId,
            Long refundCreditTotal,
            boolean reviewRequired
    ) {
        public static PeriodView of(RoyaltyPeriod p, String partnerName) {
            return new PeriodView(
                    p.getId(), p.getPartnerId(), partnerName, p.getPeriod(),
                    p.getGrossSnapshot(), p.getAdjustmentTotal(), p.getFeeRateSnapshot(), p.getFeeAmount(),
                    p.getCurrency(), p.getStatus().name(), p.getClosedByUserId(), p.getClosedAt(),
                    p.getCollectedAt(), p.getProofUrl(), p.getCreatedAt(),
                    p.getReopenedAt(), p.getReopenReason(), p.getReopenedByUserId(),
                    p.getRefundCreditTotal(), p.isReviewRequired()
            );
        }
    }

    public record AdjustmentView(
            Long id,
            Long periodId,
            Long amount,
            String reason,
            Integer createdByUserId,
            LocalDateTime createdAt
    ) {
        public static AdjustmentView of(RoyaltyAdjustment a) {
            return new AdjustmentView(a.getId(), a.getPeriodId(), a.getAmount(), a.getReason(),
                    a.getCreatedByUserId(), a.getCreatedAt());
        }
    }
}
