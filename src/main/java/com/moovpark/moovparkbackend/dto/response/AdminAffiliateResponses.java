package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.AffiliateDocument;
import com.moovpark.moovparkbackend.models.AffiliatePayout;
import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.AffiliateRule;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Response DTOs cho Admin Affiliate module — khớp 1:1 với entity, tránh leak entity ra controller. */
public class AdminAffiliateResponses {

    public record AffiliateRuleView(
            Long id,
            String productLine,
            BigDecimal commissionPercent,
            Integer recurringMonths,
            LocalDateTime validFrom,
            LocalDateTime validTo,
            boolean isActive,
            String note,
            Integer createdByUserId,
            LocalDateTime createdAt,
            boolean live
    ) {
        public static AffiliateRuleView of(AffiliateRule r, LocalDateTime now) {
            return new AffiliateRuleView(
                    r.getId(), r.getProductLine().name(), r.getCommissionPercent(),
                    r.getRecurringMonths(), r.getValidFrom(), r.getValidTo(),
                    Boolean.TRUE.equals(r.getIsActive()), r.getNote(),
                    r.getCreatedByUserId(), r.getCreatedAt(), r.isLiveAt(now)
            );
        }
    }

    public record AffiliateAccountView(
            Long id,
            String referrerType,
            Integer referrerRefId,
            String entityKind,
            String code,
            String displayName,
            String email,
            String phone,
            String taxId,
            String status,
            String kycStatus,

            String addressLine,
            String ward,
            String district,
            String province,
            String countryCode,
            String postalCode,

            String idNumber,
            LocalDate idIssuedDate,
            String idIssuedPlace,
            LocalDate dateOfBirth,

            String legalName,
            String businessRegNo,
            String repName,
            String repTitle,

            String bankName,
            String bankAccountNo,
            String bankAccountHolder,
            String bankBranch,
            String swiftCode,

            BigDecimal withholdingPercent,

            /** Link kênh/MXH — dữ liệu KOL tự khai, admin thẩm định trước khi duyệt. */
            String channelUrl,
            String audienceNote,
            String rejectReason,
            /** % giảm giá cho khách khi dùng mã này lúc checkout — null/0 = không giảm. */
            BigDecimal customerDiscountPercent,
            /** % hoa hồng riêng đè rule chung — null/0 = ăn theo rule chung. */
            BigDecimal commissionPercentOverride,
            LocalDateTime approvedAt,
            LocalDateTime createdAt
    ) {
        public static AffiliateAccountView of(AffiliateAccount a) {
            // KHÔNG map password — hash không bao giờ rời khỏi BE, kể cả cho SYSTEM_ADMIN.
            return new AffiliateAccountView(
                    a.getId(), a.getReferrerType().name(), a.getReferrerRefId(),
                    a.getEntityKind().name(),
                    a.getCode(), a.getDisplayName(), a.getEmail(), a.getPhone(),
                    a.getTaxId(), a.getStatus(), a.getKycStatus().name(),
                    a.getAddressLine(), a.getWard(), a.getDistrict(), a.getProvince(),
                    a.getCountryCode(), a.getPostalCode(),
                    a.getIdNumber(), a.getIdIssuedDate(), a.getIdIssuedPlace(), a.getDateOfBirth(),
                    a.getLegalName(), a.getBusinessRegNo(), a.getRepName(), a.getRepTitle(),
                    a.getBankName(), a.getBankAccountNo(), a.getBankAccountHolder(),
                    a.getBankBranch(), a.getSwiftCode(),
                    a.getWithholdingPercent(),
                    a.getChannelUrl(), a.getAudienceNote(), a.getRejectReason(),
                    a.getCustomerDiscountPercent(), a.getCommissionPercentOverride(),
                    a.getApprovedAt(), a.getCreatedAt()
            );
        }
    }

    public record AffiliateDocumentView(
            Long id,
            Long affiliateId,
            String docType,
            String fileUrl,
            LocalDateTime uploadedAt,
            LocalDateTime verifiedAt,
            Integer verifiedByUserId,
            String rejectReason
    ) {
        public static AffiliateDocumentView of(AffiliateDocument d) {
            return new AffiliateDocumentView(
                    d.getId(), d.getAffiliateId(), d.getDocType().name(), d.getFileUrl(),
                    d.getUploadedAt(), d.getVerifiedAt(), d.getVerifiedByUserId(), d.getRejectReason()
            );
        }
    }

    public record AffiliateReferralView(
            Long id,
            Long affiliateId,
            String referredType,
            Integer referredRefId,
            String codeSnapshot,
            String source,
            String landingPage,
            LocalDateTime attributedAt,
            Integer adminOverrideBy
    ) {
        public static AffiliateReferralView of(AffiliateReferral r) {
            return new AffiliateReferralView(
                    r.getId(), r.getAffiliateId(), r.getReferredType().name(), r.getReferredRefId(),
                    r.getCodeSnapshot(), r.getSource().name(), r.getLandingPage(),
                    r.getAttributedAt(), r.getAdminOverrideBy()
            );
        }
    }

    public record AffiliateCommissionView(
            Long id,
            Long affiliateId,
            String affiliateCode,
            String affiliateName,
            Long referralId,
            String sourceType,
            Long sourceRefId,
            String period,
            Long baseAmount,
            BigDecimal revenueSharePercent,
            BigDecimal commissionPercent,
            Long commissionAmount,
            String currency,
            String status,
            LocalDateTime holdUntil,
            Long payoutId,
            LocalDateTime createdAt
    ) {
        public static AffiliateCommissionView of(AffiliateCommission c, AffiliateAccount a) {
            return new AffiliateCommissionView(
                    c.getId(), c.getAffiliateId(),
                    a != null ? a.getCode() : null, a != null ? a.getDisplayName() : null,
                    c.getReferralId(), c.getSourceType().name(), c.getSourceRefId(), c.getPeriod(),
                    c.getBaseAmount(), c.getRevenueSharePercent(), c.getCommissionPercent(),
                    c.getCommissionAmount(), c.getCurrency(), c.getStatus().name(),
                    c.getHoldUntil(), c.getPayoutId(), c.getCreatedAt()
            );
        }
    }

    public record AffiliateBalance(String currency, long approvedAmount, int commissionCount) {}

    public record AffiliatePayoutView(
            Long id,
            Long affiliateId,
            String affiliateCode,
            String affiliateName,
            String currency,
            Long totalAmount,
            BigDecimal withholdingPercent,
            Long withholdingAmount,
            Long netAmount,
            String status,
            String proofUrl,
            String note,
            LocalDateTime paidAt,
            Integer adminId,
            LocalDateTime createdAt,
            int commissionCount
    ) {
        public static AffiliatePayoutView of(AffiliatePayout p, AffiliateAccount a, int commissionCount) {
            return new AffiliatePayoutView(
                    p.getId(), p.getAffiliateId(),
                    a != null ? a.getCode() : null, a != null ? a.getDisplayName() : null,
                    p.getCurrency(), p.getTotalAmount(),
                    p.getWithholdingPercent(), p.getWithholdingAmount(), p.getNetAmount(),
                    p.getStatus(), p.getProofUrl(), p.getNote(),
                    p.getPaidAt(), p.getAdminId(), p.getCreatedAt(), commissionCount
            );
        }
    }

    public record AffiliatePayoutResult(AffiliatePayoutView payout, List<Long> commissionIds) {}
}
