package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.GalleryImage;
import com.moovpark.moovparkbackend.repositories.GalleryImageRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.GalleryImageService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GalleryImageServiceImpl implements GalleryImageService {

    private final GalleryImageRepository galleryImageRepository;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantService tenantService;

    @Override
    @Transactional(readOnly = true)
    public List<GalleryImage> getPublicImages(Integer partnerId, String lang) {
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = resolveSourceLang(partnerId);

        return galleryImageRepository
                .findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partnerId, true)
                .stream()
                .map(g -> {
                    GalleryImage dto = new GalleryImage();
                    dto.setId(g.getId());
                    dto.setPartnerId(g.getPartnerId());
                    dto.setUrl(g.getUrl());
                    dto.setAlt(LocalizationHelper.pick(
                            g.getAltI18n(), g.getAlt(), targetLang, sourceLang));
                    dto.setCaption(LocalizationHelper.pick(
                            g.getCaptionI18n(), g.getCaption(), targetLang, sourceLang));
                    dto.setDisplayOrder(g.getDisplayOrder());
                    dto.setIsActive(g.getIsActive());
                    return dto;
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<GalleryImage> getAdminImages(Integer partnerId) {
        tenantService.assertCanManageTenantPage(partnerId);
        return galleryImageRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<GalleryImage> pageAdminImages(Integer partnerId, String search, Pageable pageable) {
        tenantService.assertCanManageTenantPage(partnerId);
        String normalizedSearch = (search == null) ? "" : search.trim();
        return galleryImageRepository.pageByPartner(partnerId, normalizedSearch, pageable);
    }

    @Override
    @Transactional
    public GalleryImage createImage(GalleryImage image) {
        // Tenant-page gate: chỉ COMPLEX được đăng ảnh gallery lên trang public.
        tenantService.assertCanManageTenantPage(image.getPartnerId());
        GalleryImage saved = galleryImageRepository.save(image);
        String srcLang = resolveSourceLang(saved.getPartnerId());
        publishTranslate(saved.getId(), "caption", saved.getCaption(), srcLang, saved.getPartnerId());
        publishTranslate(saved.getId(), "alt", saved.getAlt(), srcLang, saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public GalleryImage updateImage(Integer id, GalleryImage image) {
        GalleryImage existing = galleryImageRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Gallery image not found: " + id));
        // Tenant-page gate: record chỉ thuộc COMPLEX → chặn sửa nếu owner không phải COMPLEX.
        tenantService.assertCanManageTenantPage(existing.getPartnerId());

        boolean captionChanged = image.getCaption() != null
                && !image.getCaption().equals(existing.getCaption());
        boolean altChanged = image.getAlt() != null && !image.getAlt().equals(existing.getAlt());

        if (image.getUrl() != null) existing.setUrl(image.getUrl());
        if (image.getAlt() != null) existing.setAlt(image.getAlt());
        if (image.getCaption() != null) existing.setCaption(image.getCaption());
        if (image.getDisplayOrder() != null) existing.setDisplayOrder(image.getDisplayOrder());
        if (image.getIsActive() != null) existing.setIsActive(image.getIsActive());

        GalleryImage saved = galleryImageRepository.save(existing);
        if (captionChanged) {
            String srcLang = resolveSourceLang(saved.getPartnerId());
            publishTranslate(saved.getId(), "caption", saved.getCaption(), srcLang, saved.getPartnerId());
        }
        if (altChanged) {
            String srcLang = resolveSourceLang(saved.getPartnerId());
            publishTranslate(saved.getId(), "alt", saved.getAlt(), srcLang, saved.getPartnerId());
        }
        return saved;
    }

    @Override
    @Transactional
    public void deleteImage(Integer id) {
        GalleryImage existing = galleryImageRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Gallery image not found: " + id));
        tenantService.assertCanManageTenantPage(existing.getPartnerId());
        galleryImageRepository.delete(existing);
    }

    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }

    private void publishTranslate(Integer imageId, String field, String text, String sourceLang, Integer partnerId) {
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "galleryImage", imageId, field, text, sourceLang, partnerId));
    }
}
