package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.FranchisePage;
import com.moovpark.moovparkbackend.models.FranchiseSectionItem;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        tenantService.assertCanManageTenantPage(partnerId);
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

        // Sections động: localize label/title/description qua sections_i18n composite key.
        Map<String, Map<String, String>> secI18n = p.getSectionsI18n();
        dto.setStats(localizeItems(p.getStats(), secI18n, targetLang, sourceLang));
        dto.setFeatures(localizeItems(p.getFeatures(), secI18n, targetLang, sourceLang));
        dto.setSteps(localizeItems(p.getSteps(), secI18n, targetLang, sourceLang));
        dto.setTestimonials(localizeItems(p.getTestimonials(), secI18n, targetLang, sourceLang));
        dto.setVideoUrl(p.getVideoUrl());
        dto.setVideoHeading(LocalizationHelper.pick(
                secI18n != null ? secI18n.get("video.heading") : null, p.getVideoHeading(), targetLang, sourceLang));
        dto.setVideoBody(LocalizationHelper.pick(
                secI18n != null ? secI18n.get("video.body") : null, p.getVideoBody(), targetLang, sourceLang));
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

        // ── Sections động (stats/features/video): diff composite-key text ──────────
        // Thu thập (compositeKey → text mới) cần dịch lại + tập key hợp lệ để prune.
        Map<String, String> sectionChanges = new HashMap<>();
        Set<String> validKeys = new HashSet<>();

        boolean statsSent = incoming.getStats() != null;
        boolean featuresSent = incoming.getFeatures() != null;
        boolean stepsSent = incoming.getSteps() != null;
        boolean testimonialsSent = incoming.getTestimonials() != null;
        if (statsSent) {
            diffItems(existing.getStats(), incoming.getStats(), sectionChanges, validKeys);
            existing.setStats(incoming.getStats());
        }
        if (featuresSent) {
            diffItems(existing.getFeatures(), incoming.getFeatures(), sectionChanges, validKeys);
            existing.setFeatures(incoming.getFeatures());
        }
        if (stepsSent) {
            diffItems(existing.getSteps(), incoming.getSteps(), sectionChanges, validKeys);
            existing.setSteps(incoming.getSteps());
        }
        if (testimonialsSent) {
            diffItems(existing.getTestimonials(), incoming.getTestimonials(), sectionChanges, validKeys);
            existing.setTestimonials(incoming.getTestimonials());
        }
        if (incoming.getVideoUrl() != null)
            existing.setVideoUrl(incoming.getVideoUrl().isBlank() ? null : incoming.getVideoUrl());
        boolean videoHeadingChanged = changed(incoming.getVideoHeading(), existing.getVideoHeading());
        boolean videoBodyChanged = changed(incoming.getVideoBody(), existing.getVideoBody());
        if (incoming.getVideoHeading() != null) {
            existing.setVideoHeading(incoming.getVideoHeading());
            if (incoming.getVideoHeading().isBlank()) videoHeadingChanged = false;
            else { validKeys.add("video.heading"); if (videoHeadingChanged) sectionChanges.put("video.heading", incoming.getVideoHeading()); }
        }
        if (incoming.getVideoBody() != null) {
            existing.setVideoBody(incoming.getVideoBody());
            if (incoming.getVideoBody().isBlank()) videoBodyChanged = false;
            else { validKeys.add("video.body"); if (videoBodyChanged) sectionChanges.put("video.body", incoming.getVideoBody()); }
        }

        // Prune sections_i18n mồ côi — CHỈ khi ít nhất 1 section thực sự gửi lên
        //   (tránh xoá sạch khi PUT chỉ toggle isEnabled).
        boolean anySent = statsSent || featuresSent || stepsSent || testimonialsSent;
        if (anySent && existing.getSectionsI18n() != null) {
            // Giữ key của các list KHÔNG gửi lần này (không nằm validKeys nhưng vẫn còn dùng).
            if (!statsSent) addItemKeys(existing.getStats(), validKeys);
            if (!featuresSent) addItemKeys(existing.getFeatures(), validKeys);
            if (!stepsSent) addItemKeys(existing.getSteps(), validKeys);
            if (!testimonialsSent) addItemKeys(existing.getTestimonials(), validKeys);
            // Giữ key video nếu còn nội dung (không gửi lại field video lần này).
            if (existing.getVideoHeading() != null && !existing.getVideoHeading().isBlank()) validKeys.add("video.heading");
            if (existing.getVideoBody() != null && !existing.getVideoBody().isBlank()) validKeys.add("video.body");
            Map<String, Map<String, String>> pruned = new HashMap<>(existing.getSectionsI18n());
            pruned.keySet().retainAll(validKeys);
            existing.setSectionsI18n(pruned);
        }

        FranchisePage saved = repository.save(existing);
        String srcLang = resolveSourceLang(partnerId);
        if (titleChanged) publishTranslate(saved.getId(), "heroTitle", saved.getHeroTitle(), srcLang, partnerId);
        if (subtitleChanged) publishTranslate(saved.getId(), "heroSubtitle", saved.getHeroSubtitle(), srcLang, partnerId);
        if (contentChanged) publishTranslate(saved.getId(), "content", saved.getContent(), srcLang, partnerId);
        if (ctaHeadingChanged) publishTranslate(saved.getId(), "ctaHeading", saved.getCtaHeading(), srcLang, partnerId);
        // Sections dùng entityType riêng "franchise_section" (composite key → sections_i18n).
        for (Map.Entry<String, String> e : sectionChanges.entrySet()) {
            eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                    "franchise_section", saved.getId(), e.getKey(), e.getValue(), srcLang, partnerId));
        }
        return saved;
    }

    /** Localize list item (label/title/description) qua sections_i18n composite key. */
    private List<FranchiseSectionItem> localizeItems(
            List<FranchiseSectionItem> items, Map<String, Map<String, String>> i18n,
            String targetLang, String sourceLang) {
        if (items == null) return null;
        List<FranchiseSectionItem> out = new ArrayList<>();
        for (FranchiseSectionItem it : items) {
            FranchiseSectionItem c = it.copy();
            for (Map.Entry<String, String> e : it.translatableTexts().entrySet()) {
                String field = e.getKey();
                Map<String, String> perKey = i18n != null ? i18n.get(it.getId() + "." + field) : null;
                c.setText(field, LocalizationHelper.pick(perKey, e.getValue(), targetLang, sourceLang));
            }
            out.add(c);
        }
        return out;
    }

    /** Thêm mọi compositeKey của list vào set (dùng giữ i18n key list không gửi lại). */
    private void addItemKeys(List<FranchiseSectionItem> items, Set<String> keys) {
        if (items == null) return;
        for (FranchiseSectionItem it : items) {
            if (it.getId() == null) continue;
            for (String field : it.translatableTexts().keySet()) keys.add(it.getId() + "." + field);
        }
    }

    /** Diff list item theo id/field → thu compositeKey đổi + validKeys (mirror AboutPage). */
    private void diffItems(List<FranchiseSectionItem> oldItems, List<FranchiseSectionItem> newItems,
                           Map<String, String> changes, Set<String> validKeys) {
        Map<String, FranchiseSectionItem> oldById = new HashMap<>();
        if (oldItems != null) for (FranchiseSectionItem b : oldItems) if (b.getId() != null) oldById.put(b.getId(), b);
        for (FranchiseSectionItem nb : newItems) {
            if (nb.getId() == null) continue;
            FranchiseSectionItem ob = oldById.get(nb.getId());
            for (Map.Entry<String, String> e : nb.translatableTexts().entrySet()) {
                String key = nb.getId() + "." + e.getKey();
                validKeys.add(key);
                String oldVal = ob != null ? ob.getText(e.getKey()) : null;
                if (!e.getValue().equals(oldVal)) changes.put(key, e.getValue());
            }
        }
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
