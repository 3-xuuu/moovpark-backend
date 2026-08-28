package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.AboutBlock;
import com.moovpark.moovparkbackend.models.AboutPage;
import com.moovpark.moovparkbackend.repositories.AboutPageRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.AboutPageService;
import com.moovpark.moovparkbackend.services.RevalidationService;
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

/**
 * AboutPageServiceImpl — mirror {@link FranchisePageServiceImpl} nhưng blocks động.
 *
 * i18n: mỗi field text của block định danh bằng composite key {@code <blockId>.<field>};
 * dịch qua TranslationListener case "about_page" (blocks_i18n nested map). Localize khi
 * đọc public (pick i18n → source → default).
 */
@Service
@RequiredArgsConstructor
public class AboutPageServiceImpl implements AboutPageService {

    private final AboutPageRepository repository;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantService tenantService;
    private final RevalidationService revalidationService;

    @Override
    @Transactional
    public AboutPage getAdminPage(Integer partnerId) {
        tenantService.assertCanManageTenantPage(partnerId);
        return repository.findByPartnerId(partnerId)
                .orElseGet(() -> repository.save(
                        AboutPage.builder().partnerId(partnerId).isEnabled(false).build()));
    }

    @Override
    @Transactional(readOnly = true)
    public AboutPage getPublicPage(Integer partnerId, String lang) {
        AboutPage p = repository.findByPartnerId(partnerId)
                .filter(ap -> Boolean.TRUE.equals(ap.getIsEnabled()))
                .orElse(null);
        if (p == null) return null;

        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = resolveSourceLang(partnerId);
        Map<String, Map<String, String>> i18n = p.getBlocksI18n();

        // Clone detached + localize từng block (xem FranchisePageServiceImpl / FaqServiceImpl:
        //   tránh dirty-checking ghi đè source khi tx readOnly=false vô tình).
        List<AboutBlock> localized = new ArrayList<>();
        for (AboutBlock b : (p.getBlocks() != null ? p.getBlocks() : List.<AboutBlock>of())) {
            AboutBlock lb = b.copy();
            for (Map.Entry<String, String> e : b.translatableTexts().entrySet()) {
                String field = e.getKey();
                Map<String, String> perKey = i18n != null ? i18n.get(b.getId() + "." + field) : null;
                lb.setText(field, LocalizationHelper.pick(perKey, e.getValue(), targetLang, sourceLang));
            }
            localized.add(lb);
        }

        AboutPage dto = new AboutPage();
        dto.setId(p.getId());
        dto.setPartnerId(p.getPartnerId());
        dto.setIsEnabled(p.getIsEnabled());
        dto.setBlocks(localized);
        return dto;
    }

    @Override
    @Transactional
    public AboutPage updatePage(Integer partnerId, AboutPage incoming) {
        // Gate: chỉ tenant được phép dựng trang public (mirror franchise).
        tenantService.assertCanManageTenantPage(partnerId);

        AboutPage existing = repository.findByPartnerId(partnerId)
                .orElseGet(() -> AboutPage.builder().partnerId(partnerId).build());

        // Index block cũ theo id → diff từng field text để chỉ dịch lại field đổi.
        Map<String, AboutBlock> oldById = new HashMap<>();
        if (existing.getBlocks() != null) {
            for (AboutBlock b : existing.getBlocks()) {
                if (b.getId() != null) oldById.put(b.getId(), b);
            }
        }

        // Thu thập (compositeKey, text) cần dịch lại.
        Map<String, String> changed = new HashMap<>();
        Set<String> validKeys = new HashSet<>();
        List<AboutBlock> incomingBlocks = incoming.getBlocks();
        if (incomingBlocks != null) {
            for (AboutBlock nb : incomingBlocks) {
                if (nb.getId() == null) continue;
                AboutBlock ob = oldById.get(nb.getId());
                for (Map.Entry<String, String> e : nb.translatableTexts().entrySet()) {
                    String field = e.getKey();
                    String val = e.getValue();
                    String key = nb.getId() + "." + field;
                    validKeys.add(key);
                    String oldVal = ob != null ? ob.getText(field) : null;
                    if (!val.equals(oldVal)) changed.put(key, val);
                }
            }
            existing.setBlocks(incomingBlocks);

            // Dọn i18n mồ côi (block/field đã xoá) → không còn cache thừa.
            // CHỈ prune khi blocks THỰC SỰ gửi lên. Nếu incomingBlocks==null (vd PUT
            //   chỉ toggle isEnabled) → validKeys rỗng → retainAll sẽ XOÁ SẠCH i18n
            //   dù blocks còn nguyên. Guard trong nhánh này tránh mất cache oan.
            if (existing.getBlocksI18n() != null) {
                Map<String, Map<String, String>> pruned = new HashMap<>(existing.getBlocksI18n());
                pruned.keySet().retainAll(validKeys);
                existing.setBlocksI18n(pruned);
            }
        }

        if (incoming.getIsEnabled() != null) existing.setIsEnabled(incoming.getIsEnabled());

        AboutPage saved = repository.save(existing);

        // Purge cache Next tuc thi (tag tenant:{slug}) → admin save xong thay ngay,
        //   khong doi ISR 300s. Mirror EventServiceImpl.
        revalidationService.invalidateByPartnerId(partnerId);

        String srcLang = resolveSourceLang(partnerId);
        for (Map.Entry<String, String> e : changed.entrySet()) {
            eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                    "about_page", saved.getId(), e.getKey(), e.getValue(), srcLang, partnerId));
        }
        return saved;
    }

    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }
}
