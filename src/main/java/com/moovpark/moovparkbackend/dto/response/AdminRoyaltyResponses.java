package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.PlatformFeeRule;
import com.moovpark.moovparkbackend.models.RoyaltyAdjustment;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class AdminRoyaltyResponses {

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
            LocalDateTime createdAt
    ) {
        public static PeriodView of(RoyaltyPeriod p, String partnerName) {
            return new PeriodView(
                    p.getId(), p.getPartnerId(), partnerName, p.getPeriod(),
                    p.getGrossSnapshot(), p.getAdjustmentTotal(), p.getFeeRateSnapshot(), p.getFeeAmount(),
                    p.getCurrency(), p.getStatus().name(), p.getClosedByUserId(), p.getClosedAt(),
                    p.getCollectedAt(), p.getProofUrl(), p.getCreatedAt()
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
