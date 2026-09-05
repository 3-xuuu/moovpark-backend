package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateClickDaily;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.AffiliatePayout;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho self-service Affiliate dashboard (Center admin xem CHÍNH
 * mình, không phải SYSTEM_ADMIN).
 *
 * WHY TÁCH RIÊNG khỏi AdminAffiliateResponses dù field gần giống?
 * -> Admin xem MỌI đối tác + cần liên kết dữ liệu nội bộ (adminOverrideBy,
 *    payout bank snapshot...). Partner tự xem CHÍNH MÌNH — không có sốt sắng
 *    che field, nhưng dùng chung DTO admin dễ vô tình leak field mới ai đó
 *    thêm sau này (vd nội bộ note admin) mà không nhận ra route này public
 *    hơn. 2 DTO độc lập = an toàn theo thời gian, không phải review lại mỗi
 *    khi field admin đổi.
 */
public class PartnerAffiliateResponses {

    public record MyAffiliateView(
            Long id,
            String code,
            String displayName,
            String entityKind,
            String status,
            /** VERIFIED = đủ điều kiện được chi tiền, xem AffiliateKycStatus. */
            String kycStatus,
            LocalDateTime createdAt,

            String phone,
            String taxId,
            String channelUrl,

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
            String swiftCode
    ) {
        public static MyAffiliateView of(AffiliateAccount a) {
            return new MyAffiliateView(a.getId(), a.getCode(), a.getDisplayName(),
                    a.getEntityKind().name(), a.getStatus(), a.getKycStatus().name(), a.getCreatedAt(),
                    a.getPhone(), a.getTaxId(), a.getChannelUrl(),
                    a.getAddressLine(), a.getWard(), a.getDistrict(), a.getProvince(),
                    a.getCountryCode(), a.getPostalCode(),
                    a.getIdNumber(), a.getIdIssuedDate(), a.getIdIssuedPlace(), a.getDateOfBirth(),
                    a.getLegalName(), a.getBusinessRegNo(), a.getRepName(), a.getRepTitle(),
                    a.getBankName(), a.getBankAccountNo(), a.getBankAccountHolder(),
                    a.getBankBranch(), a.getSwiftCode());
        }
    }

    /**
     * Khách đã được referral — CHỈ lộ tên + trạng thái quy đổi, KHÔNG email/SĐT/
     * số tiền hợp đồng của khách (khách không đồng ý chia sẻ thông tin cho bên
     * thứ 3 chỉ vì họ được giới thiệu).
     */
    public record MyReferralView(
            Long id,
            String referredName,
            LocalDateTime attributedAt,
            /** REGISTERED = mới đăng ký; CONVERTED = đã có ít nhất 1 commission SaaS. */
            String stage
    ) {}

    public record MyCommissionView(
            Long id,
            String sourceType,
            String period,
            Long commissionAmount,
            String currency,
            String status,
            LocalDateTime createdAt
    ) {
        public static MyCommissionView of(AffiliateCommission c) {
            return new MyCommissionView(
                    c.getId(), c.getSourceType().name(), c.getPeriod(),
                    c.getCommissionAmount(), c.getCurrency(), c.getStatus().name(), c.getCreatedAt()
            );
        }
    }

    /**
     * 1 lần chi tiền cho chính đối tác đang xem.
     *
     * <p>WHY cho đối tác thấy? Trước đây dashboard chỉ có tổng theo trạng thái —
     * đối tác thấy tiền chuyển từ APPROVED sang PAID mà không biết chi ngày nào,
     * gộp những dòng nào, trừ thuế bao nhiêu, nên phải nhắn hỏi admin từng lần.</p>
     *
     * <p>KHÔNG lộ {@code bankInfoSnapshot} (thông tin nội bộ lúc chi) và
     * {@code adminId}. {@code proofUrl} thì có: chính đối tác là người cần đối
     * chiếu chứng từ chuyển khoản của mình.</p>
     */
    public record MyPayoutView(
            Long id,
            String currency,
            /** Tổng gộp trước thuế. */
            Long totalAmount,
            BigDecimal withholdingPercent,
            Long withholdingAmount,
            /** Số thực nhận = totalAmount − withholdingAmount. */
            Long netAmount,
            String status,
            String proofUrl,
            String note,
            LocalDateTime paidAt,
            LocalDateTime createdAt,
            int commissionCount
    ) {
        public static MyPayoutView of(AffiliatePayout p, int commissionCount) {
            return new MyPayoutView(p.getId(), p.getCurrency(), p.getTotalAmount(),
                    p.getWithholdingPercent(), p.getWithholdingAmount(), p.getNetAmount(),
                    p.getStatus(), p.getProofUrl(), p.getNote(), p.getPaidAt(), p.getCreatedAt(),
                    commissionCount);
        }
    }

    public record ClickPoint(LocalDate date, String landing, int count) {
        public static ClickPoint of(AffiliateClickDaily c) {
            return new ClickPoint(c.getClickDate(), c.getLanding(), c.getClickCount());
        }
    }

    /** Tổng hợp cho dashboard: tổng click, tổng referral, tổng đã kiếm theo currency. */
    public record MySummary(
            long totalClicks,
            long totalReferrals,
            long totalConverted,
            List<EarningsByCurrency> earnings
    ) {}

    public record EarningsByCurrency(String currency, long approvedAmount, long paidAmount, long holdAmount) {}

    public record MyAffiliateDashboard(
            MyAffiliateView account,
            MySummary summary,
            List<ClickPoint> clicks,
            List<MyReferralView> referrals,
            List<MyCommissionView> commissions,
            List<MyPayoutView> payouts
    ) {}
}
