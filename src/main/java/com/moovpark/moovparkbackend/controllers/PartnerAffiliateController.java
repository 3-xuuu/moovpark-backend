package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.PartnerAffiliateResponses.MyAffiliateDashboard;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateDashboardBuilder;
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

/**
 * PartnerAffiliateController — self-service dashboard cho Center xem CHÍNH
 * affiliate account của mình (nếu SYSTEM_ADMIN đã tạo ở /admin/system/affiliate).
 *
 * WHY 1 endpoint aggregate thay vì 4 endpoint rời (account/referrals/commissions/clicks)?
 * -> FE load dashboard 1 lần, không cần round-trip nhiều lần khi mở trang. Mirror
 *    PlanQuotaValidator.snapshot() — cùng lý do (1 query context, tính hết 1 lượt).
 *
 * WHY phần dựng dữ liệu nằm ở {@link AffiliateDashboardBuilder}?
 * -> Dùng chung với AffiliateSelfController (KOL tự đăng ký) — 2 namespace auth
 *    khác nhau nhưng cùng 1 dashboard. Xem javadoc của builder.
 */
@RestController
@RequestMapping("/api/partner/affiliate")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Partner - Affiliate", description = "Self-service affiliate dashboard")
public class PartnerAffiliateController {

    private final PartnerService partnerService;
    private final AffiliateAccountRepository accountRepository;
    private final AffiliateDashboardBuilder dashboardBuilder;

    @Operation(summary = "Dashboard affiliate của chính partner đang đăng nhập")
    @GetMapping("/me")
    @Transactional(readOnly = true)
    public ResponseEntity<MyAffiliateDashboard> me(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "30") int clickDays) {
        return ResponseEntity.ok(dashboardBuilder.build(resolveOwnAccount(user), clickDays));
    }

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
                        "You have not been granted an affiliate account. Contact MoovPark to join the partner program."));
    }
}
