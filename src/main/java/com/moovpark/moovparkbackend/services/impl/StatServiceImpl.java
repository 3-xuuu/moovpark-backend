package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Stat;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StatRepository;
import com.moovpark.moovparkbackend.services.StatService;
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
public class StatServiceImpl implements StatService {

    private final StatRepository statRepository;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantService tenantService;

    @Override
    @Transactional(readOnly = true)
    public List<Stat> getPublicStats(Integer partnerId, String lang) {
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = resolveSourceLang(partnerId);

        return statRepository.findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partnerId, true)
                .stream()
                .map(s -> {
                    Stat dto = new Stat();
                    dto.setId(s.getId());
                    dto.setPartnerId(s.getPartnerId());
                    dto.setIconName(s.getIconName());
                    dto.setValue(s.getValue());
                    dto.setSuffix(s.getSuffix());
                    dto.setLabel(LocalizationHelper.pick(s.getLabelI18n(), s.getLabel(), targetLang, sourceLang));
                    dto.setAccent(s.getAccent());
                    dto.setDisplayOrder(s.getDisplayOrder());
                    dto.setIsActive(s.getIsActive());
                    return dto;
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Stat> getAdminStats(Integer partnerId) {
        tenantService.assertCanManageTenantPage(partnerId);
        return statRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId);
    }

    @Override
    @Transactional
    public Stat createStat(Stat stat) {
        // Tenant-page gate: Stats la noi dung trang subdomain → chi COMPLEX duoc cau hinh.
        tenantService.assertCanManageTenantPage(stat.getPartnerId());
        Stat saved = statRepository.save(stat);
        String srcLang = resolveSourceLang(saved.getPartnerId());
        publishTranslate(saved.getId(), "label", saved.getLabel(), srcLang, saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public Stat updateStat(Integer id, Stat stat) {
        Stat existing = statRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Stat not found: " + id));
        // Tenant-page gate: record chỉ thuộc COMPLEX → chặn sửa nếu owner không phải COMPLEX.
        tenantService.assertCanManageTenantPage(existing.getPartnerId());

        boolean labelChanged = stat.getLabel() != null
                && !stat.getLabel().equals(existing.getLabel())
                && !stat.getLabel().isBlank();

        if (stat.getIconName() != null) existing.setIconName(stat.getIconName());
        if (stat.getValue() != null) existing.setValue(stat.getValue());
        if (stat.getSuffix() != null) existing.setSuffix(stat.getSuffix());
        if (stat.getLabel() != null) existing.setLabel(stat.getLabel());
        if (stat.getAccent() != null) existing.setAccent(stat.getAccent());
        if (stat.getDisplayOrder() != null) existing.setDisplayOrder(stat.getDisplayOrder());
        if (stat.getIsActive() != null) existing.setIsActive(stat.getIsActive());

        Stat saved = statRepository.save(existing);
        if (labelChanged) {
            String srcLang = resolveSourceLang(saved.getPartnerId());
            publishTranslate(saved.getId(), "label", saved.getLabel(), srcLang, saved.getPartnerId());
        }
        return saved;
    }

    @Override
    @Transactional
    public void deleteStat(Integer id) {
        Stat existing = statRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Stat not found: " + id));
        tenantService.assertCanManageTenantPage(existing.getPartnerId());
        statRepository.delete(existing);
    }

    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }

    private void publishTranslate(Integer statId, String field, String text, String sourceLang, Integer partnerId) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "stat", statId, field, text, sourceLang, partnerId));
    }
}
