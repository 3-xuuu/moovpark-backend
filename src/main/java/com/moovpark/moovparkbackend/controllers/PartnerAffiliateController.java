package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.PartnerAffiliateResponses.*;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateClickDaily;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionStatus;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateClickDailyRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateReferralRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * PartnerAffiliateController — self-service dashboard cho Center xem CHÍNH
 * affiliate account của mình (nếu SYSTEM_ADMIN đã tạo ở /admin/system/affiliate).
 *
 * WHY 1 endpoint aggregate thay vì 4 endpoint rời (account/referrals/commissions/clicks)?
 * -> FE load dashboard 1 lần, không cần round-trip nhiều lần khi mở trang. Mirror
 *    PlanQuotaValidator.snapshot() — cùng lý do (1 query context, tính hết 1 lượt).
 */
@RestController
@RequestMapping("/api/partner/affiliate")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Partner - Affiliate", description = "Self-service affiliate dashboard")
public class PartnerAffiliateController {

    private final PartnerService partnerService;
    private final AffiliateAccountRepository accountRepository;
    private final AffiliateReferralRepository referralRepository;
    private final AffiliateCommissionRepository commissionRepository;
    private final AffiliateClickDailyRepository clickRepository;
    private final PartnerRepository partnerRepository;
    private final InvestmentRepository investmentRepository;

    @Operation(summary = "Dashboard affiliate của chính partner đang đăng nhập")
    @GetMapping("/me")
    @Transactional(readOnly = true)
    public ResponseEntity<MyAffiliateDashboard> me(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "30") int clickDays) {

        AffiliateAccount account = resolveOwnAccount(user);

        List<AffiliateReferral> referrals = referralRepository
                .findAllByAffiliateIdOrderByAttributedAtDesc(account.getId());
        List<AffiliateCommission> commissions = commissionRepository
                .findAllByAffiliateIdOrderByCreatedAtDesc(account.getId());
        List<AffiliateClickDaily> clicks = clickRepository
                .findAllByCodeAndClickDateGreaterThanEqualOrderByClickDateAsc(
                        account.getCode(), LocalDate.now().minusDays(Math.max(1, clickDays)));

        // Referral nào đã "chuyển đổi" (đã có >=1 commission SaaS/Franchise gắn với nó).
        Set<Long> convertedReferralIds = new HashSet<>();
        for (AffiliateCommission c : commissions) {
            convertedReferralIds.add(c.getReferralId());
        }

        List<MyReferralView> referralViews = buildReferralViews(referrals, convertedReferralIds);
        List<MyCommissionView> commissionViews = commissions.stream().map(MyCommissionView::of).toList();
        List<ClickPoint> clickPoints = clicks.stream().map(ClickPoint::of).toList();

        long totalClicks = clicks.stream().mapToLong(AffiliateClickDaily::getClickCount).sum();
        MySummary summary = new MySummary(
                totalClicks, referrals.size(), convertedReferralIds.size(),
                buildEarnings(commissions)
        );

        return ResponseEntity.ok(new MyAffiliateDashboard(
                MyAffiliateView.of(account), summary, clickPoints, referralViews, commissionViews));
    }

    // ===================================================
    // HELPERS
    // ===================================================

    /**
     * Resolve affiliate account của user đang đăng nhập — CHỈ theo đúng
     * partnerId đang login, KHÔNG fallback lên ROOT (parentId).
     *
     * WHY bỏ fallback lên parentId (trước đây có)?
     * -> Affiliate dashboard lộ số tiền hoa hồng thật của ROOT (tài khoản mà
     *    Zone con không có quyền quản lý — xem Staff Hierarchy: Zone không có
     *    staff riêng, quan hệ auth 1 chiều cha→con, không phải con→cha). Zone
     *    đăng nhập cùng hệ với Center có affiliate account sẽ VÔ TÌNH xem được
     *    dashboard tài chính của Center. Nếu sau này cần Zone xem hộ, phải đi
     *    qua Branch Delegation (delegatedCapabilities) như các module khác,
     *    không phải fallback ngầm ở đây.
     */
    private AffiliateAccount resolveOwnAccount(User user) {
        var partner = partnerService.findByUserId(user.getId());

        return accountRepository.findByReferrerTypeAndReferrerRefId(AffiliateReferrerType.PARTNER, partner.id())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Bạn chưa được cấp tài khoản affiliate. Liên hệ MoovPark để tham gia chương trình đối tác."));
    }

    private List<MyReferralView> buildReferralViews(List<AffiliateReferral> referrals, Set<Long> convertedReferralIds) {
        Set<Integer> partnerIds = new HashSet<>();
        Set<Integer> investmentIds = new HashSet<>();
        for (AffiliateReferral r : referrals) {
            if (r.getReferredType() == com.moovpark.moovparkbackend.models.enums.AffiliateReferredType.PARTNER) {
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
            String name = r.getReferredType() == com.moovpark.moovparkbackend.models.enums.AffiliateReferredType.PARTNER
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
