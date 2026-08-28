package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.SafetyPillar;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.SafetyPillarRepository;
import com.moovpark.moovparkbackend.services.SafetyPillarService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SafetyPillarServiceImpl implements SafetyPillarService {

    private final SafetyPillarRepository safetyPillarRepository;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantService tenantService;

    @Override
    @Transactional(readOnly = true)
    public List<SafetyPillar> getPublicPillars(Integer partnerId, String lang) {
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = resolveSourceLang(partnerId);

        return safetyPillarRepository
                .findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partnerId, true)
                .stream()
                .map(p -> {
                    SafetyPillar dto = new SafetyPillar();
                    dto.setId(p.getId());
                    dto.setPartnerId(p.getPartnerId());
                    dto.setIconName(p.getIconName());
                    dto.setTitle(LocalizationHelper.pick(
                            p.getTitleI18n(), p.getTitle(), targetLang, sourceLang));
                    dto.setDescription(LocalizationHelper.pick(
                            p.getDescriptionI18n(), p.getDescription(), targetLang, sourceLang));
                    dto.setAccent(p.getAccent());
                    dto.setDisplayOrder(p.getDisplayOrder());
                    dto.setIsActive(p.getIsActive());
                    return dto;
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SafetyPillar> getAdminPillars(Integer partnerId) {
        tenantService.assertCanManageTenantPage(partnerId);
        return safetyPillarRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId);
    }

    @Override
    @Transactional
    public SafetyPillar createPillar(SafetyPillar pillar) {
        // Tenant-page gate: Safety pillars la noi dung trang subdomain → chi COMPLEX duoc cau hinh.
        tenantService.assertCanManageTenantPage(pillar.getPartnerId());
        SafetyPillar saved = safetyPillarRepository.save(pillar);
        String srcLang = resolveSourceLang(saved.getPartnerId());
        publishTranslate(saved.getId(), "title", saved.getTitle(), srcLang, saved.getPartnerId());
        publishTranslate(saved.getId(), "description", saved.getDescription(), srcLang, saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public SafetyPillar updatePillar(Integer id, SafetyPillar pillar) {
        SafetyPillar existing = safetyPillarRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Safety pillar not found: " + id));
        // Tenant-page gate: record chỉ thuộc COMPLEX → chặn sửa nếu owner không phải COMPLEX.
        tenantService.assertCanManageTenantPage(existing.getPartnerId());

        boolean titleChanged = pillar.getTitle() != null
                && !pillar.getTitle().equals(existing.getTitle())
                && !pillar.getTitle().isBlank();
        boolean descChanged = pillar.getDescription() != null
                && !pillar.getDescription().equals(existing.getDescription())
                && !pillar.getDescription().isBlank();

        if (pillar.getIconName() != null) existing.setIconName(pillar.getIconName());
        if (pillar.getTitle() != null) existing.setTitle(pillar.getTitle());
        if (pillar.getDescription() != null) existing.setDescription(pillar.getDescription());
        if (pillar.getAccent() != null) existing.setAccent(pillar.getAccent());
        if (pillar.getDisplayOrder() != null) existing.setDisplayOrder(pillar.getDisplayOrder());
        if (pillar.getIsActive() != null) existing.setIsActive(pillar.getIsActive());

        SafetyPillar saved = safetyPillarRepository.save(existing);
        String srcLang = resolveSourceLang(saved.getPartnerId());
        if (titleChanged) publishTranslate(saved.getId(), "title", saved.getTitle(), srcLang, saved.getPartnerId());
        if (descChanged) publishTranslate(saved.getId(), "description", saved.getDescription(), srcLang, saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public void deletePillar(Integer id) {
        SafetyPillar existing = safetyPillarRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Safety pillar not found: " + id));
        tenantService.assertCanManageTenantPage(existing.getPartnerId());
        safetyPillarRepository.delete(existing);
    }

    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }

    private void publishTranslate(Integer pillarId, String field, String text, String sourceLang, Integer partnerId) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "safetyPillar", pillarId, field, text, sourceLang, partnerId));
    }
}
