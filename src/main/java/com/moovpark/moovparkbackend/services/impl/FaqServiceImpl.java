package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Faq;
import com.moovpark.moovparkbackend.repositories.FaqRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.FaqService;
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
public class FaqServiceImpl implements FaqService {

    private final FaqRepository faqRepository;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantService tenantService;
    /** B9: FAQ đổi → ai-service bỏ cache tenant block (fire-and-forget). */
    private final com.moovpark.moovparkbackend.services.AiServiceClient aiServiceClient;

    @Override
    @Transactional(readOnly = true)
    public List<Faq> getPublicFaqs(Integer partnerId, String lang) {
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = resolveSourceLang(partnerId);

        // WHY clone vao Faq moi thay vi mutate?
        //   → entity Hibernate-managed; mutate trong @Transactional se trigger UPDATE
        //     dirty checking → ghi de DB voi gia tri da localize. Clone tach detached.
        return faqRepository.findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partnerId, true).stream()
                .map(f -> {
                    // WHY new Faq() + setter thay vi SuperBuilder?
                    //   → SuperBuilder generic <? extends Faq> ket hop voi stream toList()
                    //     gay loi capture type. No-arg + setter ngan gon, type-safe.
                    Faq dto = new Faq();
                    dto.setId(f.getId());
                    dto.setPartnerId(f.getPartnerId());
                    dto.setQuestion(LocalizationHelper.pick(f.getQuestionI18n(), f.getQuestion(), targetLang, sourceLang));
                    dto.setAnswer(LocalizationHelper.pick(f.getAnswerI18n(), f.getAnswer(), targetLang, sourceLang));
                    dto.setDisplayOrder(f.getDisplayOrder());
                    dto.setIsActive(f.getIsActive());
                    return dto;
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Faq> getAdminFaqs(Integer partnerId) {
        tenantService.assertCanManageTenantPage(partnerId);
        return faqRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId);
    }

    @Override
    @Transactional
    public Faq createFaq(Faq faq) {
        // Tenant-page gate: chỉ COMPLEX được đăng FAQ lên trang public.
        tenantService.assertCanManageTenantPage(faq.getPartnerId());
        Faq saved = faqRepository.save(faq);
        // Tao moi → fanout dich question + answer.
        String srcLang = resolveSourceLang(saved.getPartnerId());
        publishTranslate(saved.getId(), "question", saved.getQuestion(), srcLang, saved.getPartnerId());
        publishTranslate(saved.getId(), "answer", saved.getAnswer(), srcLang, saved.getPartnerId());
        aiServiceClient.invalidateCacheAsync(saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public Faq updateFaq(Integer id, Faq faq) {
        Faq existing = faqRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("FAQ not found"));
        // Tenant-page gate: record chỉ thuộc COMPLEX → chặn sửa nếu owner không phải COMPLEX.
        tenantService.assertCanManageTenantPage(existing.getPartnerId());

        // Track changed → publish chi khi value thuc su doi.
        boolean questionChanged = faq.getQuestion() != null
                && !faq.getQuestion().equals(existing.getQuestion())
                && !faq.getQuestion().isBlank();
        boolean answerChanged = faq.getAnswer() != null
                && !faq.getAnswer().equals(existing.getAnswer())
                && !faq.getAnswer().isBlank();

        if (faq.getQuestion() != null) existing.setQuestion(faq.getQuestion());
        if (faq.getAnswer() != null) existing.setAnswer(faq.getAnswer());
        if (faq.getDisplayOrder() != null) existing.setDisplayOrder(faq.getDisplayOrder());
        if (faq.getIsActive() != null) existing.setIsActive(faq.getIsActive());

        Faq saved = faqRepository.save(existing);
        String srcLang = resolveSourceLang(saved.getPartnerId());
        if (questionChanged) publishTranslate(saved.getId(), "question", saved.getQuestion(), srcLang, saved.getPartnerId());
        if (answerChanged) publishTranslate(saved.getId(), "answer", saved.getAnswer(), srcLang, saved.getPartnerId());
        aiServiceClient.invalidateCacheAsync(saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public void deleteFaq(Integer id) {
        // Load trước để lấy partnerId → gate COMPLEX rồi mới xóa (deleteById trần không gate được).
        Faq existing = faqRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("FAQ not found"));
        tenantService.assertCanManageTenantPage(existing.getPartnerId());
        faqRepository.delete(existing);
        aiServiceClient.invalidateCacheAsync(existing.getPartnerId());
    }

    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }

    private void publishTranslate(Integer faqId, String field, String text, String sourceLang, Integer partnerId) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "faq", faqId, field, text, sourceLang, partnerId));
    }
}
