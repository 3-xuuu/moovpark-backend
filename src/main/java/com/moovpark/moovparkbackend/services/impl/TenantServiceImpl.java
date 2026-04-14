package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.TenantResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.utils.SlugGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * TenantService — xử lý subdomain/tenant logic.
 *
 * WHY tách riêng khỏi PartnerService?
 * -> Single Responsibility: tenant concerns (slug, subdomain, public data)
 *    khác với partner CRUD. Giúp public endpoint không phải expose toàn bộ
 *    dependency của PartnerServiceImpl (password encoder, file service, etc.).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TenantServiceImpl implements TenantService {

    private final PartnerRepository partnerRepository;

    @Value("${app.tenant.base-domain:moovpark.com}")
    private String baseDomain;

    // ==========================================
    // PUBLIC API — resolve slug
    // ==========================================

    /**
     * WHY block Trial ở public endpoint?
     * -> Trial chưa trả tiền → không có quyền có subdomain.
     *    Nếu có ai đó (hoặc hacker) cố tạo slug bằng tay cho Trial partner
     *    rồi truy cập public URL, endpoint này chặn.
     *    Visitor thấy 404, không phải trang trung tâm.
     */
    @Override
    @Transactional(readOnly = true)
    public PublicTenantResponse getTenantBySlug(String slug) {
        Partner partner = partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + slug));

        // Block Trial — subdomain là tính năng trả phí
        if (isTrialPlan(partner)) {
            throw new ResourceNotFoundException("Tenant not available: " + slug);
        }

        // CENTER subdomain → include sub-partners directory
        List<SubPartnerBrief> subPartners = null;
        if (partner.getType() == PartnerType.CENTER) {
            subPartners = partnerRepository.findByParentId(partner.getId()).stream()
                    // WHY filter Trial sub-partners?
                    // -> Sub-partner Trial cũng không nên hiện trên directory
                    //    (chưa trả tiền, chưa sẵn sàng, chưa có content)
                    .filter(child -> !isTrialPlan(child))
                    .map(this::toSubPartnerBrief)
                    .toList();
        }

        return new PublicTenantResponse(
                partner.getId(),
                partner.getSlug(),
                partner.getType() != null ? partner.getType().name() : "PARTNER",
                partner.getName(),
                partner.getIntroduction(),
                partner.getAvatarUrl(),
                partner.getCoverUrl(),
                partner.getEmail(),
                partner.getPhone(),
                partner.getAddress(),
                subPartners
        );
    }

    // ==========================================
    // ADMIN API — tenant info cho Partner hiện tại
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public TenantAdminInfo getAdminInfo(Integer partnerId) {
        Partner partner = findPartner(partnerId);
        boolean isTrial = isTrialPlan(partner);

        int subPartnerCount = partner.getType() == PartnerType.CENTER
                ? partnerRepository.findIdsByParentId(partner.getId()).size()
                : 0;

        // WHY trả subdomainUrl = null khi Trial?
        // -> Dù Partner có slug (legacy data), Trial không có quyền subdomain.
        //    Frontend dựa vào subdomainUrl == null để ẩn link "Open subdomain".
        String subdomainUrl = (partner.getSlug() != null && !isTrial)
                ? "https://" + partner.getSlug() + "." + baseDomain
                : null;

        return new TenantAdminInfo(
                partner.getId(),
                isTrial ? null : partner.getSlug(), // Trial → trả slug null để FE ẩn
                subdomainUrl,
                partner.getType() != null ? partner.getType().name() : "PARTNER",
                partner.getName(),
                partner.getIntroduction(),
                partner.getAvatarUrl(),
                partner.getCoverUrl(),
                subPartnerCount,
                partner.getSlug() != null && !isTrial
                        && "ACTIVATE".equalsIgnoreCase(String.valueOf(partner.getStatus()))
        );
    }

    // ==========================================
    // AUTO-PROVISION SLUG
    // ==========================================

    /**
     * WHY block Trial ở đây thay vì chỉ ở public endpoint?
     * -> Defense-in-depth: ngăn slug bị tạo cho Trial từ bất kỳ caller nào
     *    (SubscriptionService callback, admin manual trigger, etc.).
     *    Slug là resource (unique column) — tạo rồi không dễ thu hồi.
     *    Trial không được "chiếm" slug mà chưa trả tiền.
     *
     * Flow đúng:
     *   Trial → mua gói → planName đổi sang "Professional" → TỪ ĐÓ mới ensureSlug().
     *   SubscriptionServiceImpl.upgradePartnerPlan() sẽ gọi ensureSlug() SAU KHI
     *   đã set planName và isTrial=false.
     */
    @Override
    @Transactional
    public String ensureSlug(Integer partnerId) {
        Partner partner = findPartner(partnerId);

        // Block Trial — không cho chiếm slug khi chưa trả tiền
        if (isTrialPlan(partner)) {
            throw new BusinessException(
                    "Subdomain is a paid feature. Please upgrade your plan to activate your subdomain.");
        }

        // Đã có slug → trả luôn, không đổi (idempotent)
        if (partner.getSlug() != null && !partner.getSlug().isBlank()) {
            return partner.getSlug();
        }

        // Generate từ name → đảm bảo unique bằng cách thêm suffix
        String baseSlug = SlugGenerator.toSlug(partner.getName());
        if (baseSlug.isBlank()) {
            baseSlug = "partner-" + partnerId;
        }

        String uniqueSlug = resolveUniqueSlug(baseSlug);
        partner.setSlug(uniqueSlug);
        partnerRepository.save(partner);

        log.info("Auto-provisioned slug for partnerId={}: {}", partnerId, uniqueSlug);
        return uniqueSlug;
    }

    // ==========================================
    // PRIVATE HELPERS
    // ==========================================

    /**
     * WHY helper method thay vì inline check?
     * -> Logic "is Trial" có 2 conditions:
     *    1. isTrial == true (explicit flag)
     *    2. planName == null/blank/"Trial" (fallback cho legacy data)
     *    Gom lại 1 method tránh duplicate logic ở 3+ chỗ.
     */
    private boolean isTrialPlan(Partner partner) {
        if (Boolean.TRUE.equals(partner.getIsTrial())) return true;
        PlanType plan = PlanType.fromDisplayName(partner.getPlanName());
        return plan == PlanType.TRIAL;
    }

    private Partner findPartner(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
    }

    private String resolveUniqueSlug(String baseSlug) {
        if (!partnerRepository.existsBySlug(baseSlug)) return baseSlug;
        for (int i = 2; i <= 100; i++) {
            String candidate = baseSlug + "-" + i;
            if (!partnerRepository.existsBySlug(candidate)) return candidate;
        }
        throw new IllegalStateException("Cannot generate unique slug for: " + baseSlug);
    }

    private SubPartnerBrief toSubPartnerBrief(Partner p) {
        return new SubPartnerBrief(
                p.getId(), p.getSlug(), p.getName(),
                p.getIntroduction(), p.getAvatarUrl(), p.getCoverUrl(),
                p.getAddress(), p.getPhone()
        );
    }
}
