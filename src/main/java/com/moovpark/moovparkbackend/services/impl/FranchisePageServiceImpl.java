package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.FranchisePage;
import com.moovpark.moovparkbackend.repositories.FranchisePageRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.FranchisePageService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FranchisePageServiceImpl implements FranchisePageService {

    private final FranchisePageRepository repository;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantService tenantService;

    @Override
    @Transactional
    public FranchisePage getAdminPage(Integer partnerId) {
        return repository.findByPartnerId(partnerId)
                .orElseGet(() -> repository.save(
                        FranchisePage.builder().partnerId(partnerId).isEnabled(false).build()));
    }

    @Override
    @Transactional(readOnly = true)
    public FranchisePage getPublicPage(Integer partnerId, String lang) {
        FranchisePage p = repository.findByPartnerId(partnerId)
                .filter(fp -> Boolean.TRUE.equals(fp.getIsEnabled()))
                .orElse(null);
        if (p == null) return null;

        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = resolveSourceLang(partnerId);

        // Clone detached + localize (xem FaqServiceImpl: tránh dirty-checking ghi đè).
        FranchisePage dto = new FranchisePage();
        dto.setId(p.getId());
        dto.setPartnerId(p.getPartnerId());
        dto.setIsEnabled(p.getIsEnabled());
        dto.setHeroTitle(LocalizationHelper.pick(p.getHeroTitleI18n(), p.getHeroTitle(), targetLang, sourceLang));
        dto.setHeroSubtitle(LocalizationHelper.pick(p.getHeroSubtitleI18n(), p.getHeroSubtitle(), targetLang, sourceLang));
        dto.setContent(LocalizationHelper.pick(p.getContentI18n(), p.getContent(), targetLang, sourceLang));
        dto.setCoverImageUrl(p.getCoverImageUrl());
        dto.setCtaHeading(LocalizationHelper.pick(p.getCtaHeadingI18n(), p.getCtaHeading(), targetLang, sourceLang));
        // Gate: KHÔNG set guideFileUrl (khỏi lộ URL) — chỉ báo có/không để FE hiện nút.
        dto.setHasGuide(p.getGuideFileUrl() != null && !p.getGuideFileUrl().isBlank());
        return dto;
    }

    @Override
    @Transactional
    public FranchisePage updatePage(Integer partnerId, FranchisePage incoming) {
        // Gate: chỉ COMPLEX được dựng trang public.
        tenantService.assertCanManageTenantPage(partnerId);

        FranchisePage existing = repository.findByPartnerId(partnerId)
                .orElseGet(() -> FranchisePage.builder().partnerId(partnerId).build());

        boolean titleChanged = changed(incoming.getHeroTitle(), existing.getHeroTitle());
        boolean subtitleChanged = changed(incoming.getHeroSubtitle(), existing.getHeroSubtitle());
        boolean contentChanged = changed(incoming.getContent(), existing.getContent());
        boolean ctaHeadingChanged = changed(incoming.getCtaHeading(), existing.getCtaHeading());

        if (incoming.getHeroTitle() != null) existing.setHeroTitle(incoming.getHeroTitle());
        if (incoming.getHeroSubtitle() != null) existing.setHeroSubtitle(incoming.getHeroSubtitle());
        if (incoming.getContent() != null) existing.setContent(incoming.getContent());
        if (incoming.getCoverImageUrl() != null) existing.setCoverImageUrl(incoming.getCoverImageUrl());
        // Chuỗi rỗng = gỡ tài liệu (set null); non-null non-empty = cập nhật.
        if (incoming.getGuideFileUrl() != null)
            existing.setGuideFileUrl(incoming.getGuideFileUrl().isBlank() ? null : incoming.getGuideFileUrl());
        if (incoming.getCtaHeading() != null) existing.setCtaHeading(incoming.getCtaHeading());
        if (incoming.getIsEnabled() != null) existing.setIsEnabled(incoming.getIsEnabled());

        FranchisePage saved = repository.save(existing);
        String srcLang = resolveSourceLang(partnerId);
        if (titleChanged) publishTranslate(saved.getId(), "heroTitle", saved.getHeroTitle(), srcLang, partnerId);
        if (subtitleChanged) publishTranslate(saved.getId(), "heroSubtitle", saved.getHeroSubtitle(), srcLang, partnerId);
        if (contentChanged) publishTranslate(saved.getId(), "content", saved.getContent(), srcLang, partnerId);
        if (ctaHeadingChanged) publishTranslate(saved.getId(), "ctaHeading", saved.getCtaHeading(), srcLang, partnerId);
        return saved;
    }

    private boolean changed(String incoming, String current) {
        return incoming != null && !incoming.isBlank() && !incoming.equals(current);
    }

    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }

    private void publishTranslate(Integer id, String field, String text, String sourceLang, Integer partnerId) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "franchise_page", id, field, text, sourceLang, partnerId));
    }
}
