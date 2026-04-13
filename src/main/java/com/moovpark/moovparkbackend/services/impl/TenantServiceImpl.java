package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.TenantResponses.*;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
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

    @Override
    @Transactional(readOnly = true)
    public PublicTenantResponse getTenantBySlug(String slug) {
        Partner partner = partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + slug));

        // CENTER subdomain → include sub-partners directory
        List<SubPartnerBrief> subPartners = null;
        if (partner.getType() == PartnerType.CENTER) {
            subPartners = partnerRepository.findByParentId(partner.getId()).stream()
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

        int subPartnerCount = partner.getType() == PartnerType.CENTER
                ? partnerRepository.findIdsByParentId(partner.getId()).size()
                : 0;

        String subdomainUrl = partner.getSlug() != null
                ? "https://" + partner.getSlug() + "." + baseDomain
                : null;

        return new TenantAdminInfo(
                partner.getId(),
                partner.getSlug(),
                subdomainUrl,
                partner.getType() != null ? partner.getType().name() : "PARTNER",
                partner.getName(),
                partner.getIntroduction(),
                partner.getAvatarUrl(),
                partner.getCoverUrl(),
                subPartnerCount,
                partner.getSlug() != null && "ACTIVATE".equalsIgnoreCase(String.valueOf(partner.getStatus()))
        );
    }

    // ==========================================
    // AUTO-PROVISION SLUG
    // ==========================================

    /**
     * WHY idempotent?
     * -> Gọi nhiều lần từ SubscriptionService callback → không tạo slug mới nếu đã có.
     *    Tránh phá URL subdomain cũ nếu user đã share link.
     */
    @Override
    @Transactional
    public String ensureSlug(Integer partnerId) {
        Partner partner = findPartner(partnerId);

        // Đã có slug → trả luôn, không đổi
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

    private Partner findPartner(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
    }

    /**
     * Đảm bảo slug unique. Nếu trùng → thêm suffix số: "kidsmoov" → "kidsmoov-2".
     * WHY giới hạn 100 lần?
     * -> Tránh infinite loop khi có bug. 100 là giới hạn thực tế đủ lớn.
     */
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
