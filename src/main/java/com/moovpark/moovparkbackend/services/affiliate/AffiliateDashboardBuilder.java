package com.moovpark.moovparkbackend.services.affiliate;

import com.moovpark.moovparkbackend.dto.response.PartnerAffiliateResponses.*;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateClickDaily;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionStatus;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.repositories.AffiliateClickDailyRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateReferralRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dựng dashboard affiliate cho 1 account bất kỳ.
 *
 * <p><b>WHY tách khỏi PartnerAffiliateController?</b> 2 loại affiliate xem cùng
 * một dashboard nhưng đăng nhập bằng 2 namespace auth khác nhau:</p>
 * <ul>
 *   <li>{@code PARTNER} — Center/Complex, login tài khoản tenant (bảng users)</li>
 *   <li>{@code STANDALONE} — KOL tự đăng ký, login riêng (bảng affiliate_accounts)</li>
 * </ul>
 * <p>Chỉ khác cách <i>resolve ra account</i>; phần dựng dữ liệu giống hệt. Nhân
 * đôi logic sẽ dẫn tới 2 dashboard lệch nhau khi sửa 1 bên.</p>
 */
@Component
@RequiredArgsConstructor
public class AffiliateDashboardBuilder {

    private final AffiliateReferralRepository referralRepository;
    private final AffiliateCommissionRepository commissionRepository;
    private final AffiliateClickDailyRepository clickRepository;
    private final com.moovpark.moovparkbackend.repositories.AffiliatePayoutRepository payoutRepository;
    private final PartnerRepository partnerRepository;
    private final InvestmentRepository investmentRepository;

    public MyAffiliateDashboard build(AffiliateAccount account, int clickDays) {
        List<AffiliateReferral> referrals = referralRepository
                .findAllByAffiliateIdOrderByAttributedAtDesc(account.getId());
        List<AffiliateCommission> commissions = commissionRepository
                .findAllByAffiliateIdOrderByCreatedAtDesc(account.getId());
        List<AffiliateClickDaily> clicks = clickRepository
                .findAllByCodeAndClickDateGreaterThanEqualOrderByClickDateAsc(
                        account.getCode(), LocalDate.now().minusDays(Math.max(1, clickDays)));

        // Referral nào đã "chuyển đổi" (đã có >=1 commission gắn với nó).
        // Bỏ qua null: dòng MANUAL_ADJUSTMENT có thể không gắn khách nào.
        Set<Long> convertedReferralIds = new HashSet<>();
        for (AffiliateCommission c : commissions) {
            if (c.getReferralId() != null) convertedReferralIds.add(c.getReferralId());
        }

        List<MyReferralView> referralViews = buildReferralViews(referrals, convertedReferralIds);
        List<MyCommissionView> commissionViews = commissions.stream().map(MyCommissionView::of).toList();
        List<ClickPoint> clickPoints = clicks.stream().map(ClickPoint::of).toList();

        long totalClicks = clicks.stream().mapToLong(AffiliateClickDaily::getClickCount).sum();
        MySummary summary = new MySummary(
                totalClicks, referrals.size(), convertedReferralIds.size(), buildEarnings(commissions));

        return new MyAffiliateDashboard(
                MyAffiliateView.of(account), summary, clickPoints, referralViews, commissionViews,
                buildPayoutViews(account.getId(), commissions));
    }

    /**
     * Lịch sử chi tiền của chính đối tác.
     *
     * <p>Số dòng hoa hồng trong mỗi phiếu đếm từ danh sách commission ĐÃ tải ở
     * trên (mọi dòng của account này), nên không phát sinh query thêm.</p>
     */
    private List<MyPayoutView> buildPayoutViews(Long affiliateId, List<AffiliateCommission> commissions) {
        Map<Long, Integer> countByPayoutId = new HashMap<>();
        for (AffiliateCommission c : commissions) {
            if (c.getPayoutId() != null) {
                countByPayoutId.merge(c.getPayoutId(), 1, Integer::sum);
            }
        }
        return payoutRepository.findAllByAffiliateIdOrderByCreatedAtDesc(affiliateId).stream()
                .map(p -> MyPayoutView.of(p, countByPayoutId.getOrDefault(p.getId(), 0)))
                .toList();
    }

    private List<MyReferralView> buildReferralViews(List<AffiliateReferral> referrals, Set<Long> convertedReferralIds) {
        Set<Integer> partnerIds = new HashSet<>();
        Set<Integer> investmentIds = new HashSet<>();
        for (AffiliateReferral r : referrals) {
            if (r.getReferredType() == AffiliateReferredType.PARTNER) {
                partnerIds.add(r.getReferredRefId());
            } else {
                investmentIds.add(r.getReferredRefId());
            }
        }
        Map<Integer, String> partnerNames = new HashMap<>();
        if (!partnerIds.isEmpty()) {
            for (Partner p : partnerRepository.findAllById(partnerIds)) {
                partnerNames.put(p.getId(), p.getName());
            }
        }
        Map<Integer, String> investmentNames = new HashMap<>();
        if (!investmentIds.isEmpty()) {
            for (Investment i : investmentRepository.findAllById(investmentIds)) {
                investmentNames.put(i.getId(), i.getFullName());
            }
        }

        return referrals.stream().map(r -> {
            String name = r.getReferredType() == AffiliateReferredType.PARTNER
                    ? partnerNames.getOrDefault(r.getReferredRefId(), "Partner #" + r.getReferredRefId())
                    : investmentNames.getOrDefault(r.getReferredRefId(), "Investment #" + r.getReferredRefId());
            String stage = convertedReferralIds.contains(r.getId()) ? "CONVERTED" : "REGISTERED";
            return new MyReferralView(r.getId(), name, r.getAttributedAt(), stage);
        }).toList();
    }

    private List<EarningsByCurrency> buildEarnings(List<AffiliateCommission> commissions) {
        Map<String, long[]> byCurrency = new HashMap<>(); // [approved, paid, hold]
        for (AffiliateCommission c : commissions) {
            long[] agg = byCurrency.computeIfAbsent(c.getCurrency(), k -> new long[3]);
            if (c.getStatus() == AffiliateCommissionStatus.APPROVED) agg[0] += c.getCommissionAmount();
            else if (c.getStatus() == AffiliateCommissionStatus.PAID) agg[1] += c.getCommissionAmount();
            else if (c.getStatus() == AffiliateCommissionStatus.HOLD) agg[2] += c.getCommissionAmount();
        }
        return byCurrency.entrySet().stream()
                .map(e -> new EarningsByCurrency(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2]))
                .toList();
    }
}
