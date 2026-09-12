package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.AiSuggestedQuestion;
import com.moovpark.moovparkbackend.repositories.AiSuggestedQuestionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.AiSuggestedQuestionService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * AiSuggestedQuestionServiceImpl — CRUD câu hỏi gợi ý + auto-dịch (mirror FaqService).
 *
 * WHY KHÔNG gate assertCanManageTenantPage như Faq?
 *   → Faq chỉ COMPLEX được đăng (trang public self-service). Câu hỏi gợi ý dùng cho
 *     chatbot AI của MỌI tenant (center lẫn complex đều có widget) → không giới hạn
 *     theo loại tenant, chỉ scope theo partnerId.
 */
@Service
@RequiredArgsConstructor
public class AiSuggestedQuestionServiceImpl implements AiSuggestedQuestionService {

    private final AiSuggestedQuestionRepository repository;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantService tenantService;
    /** B9: câu gợi ý đổi → ai-service bỏ cache tenant block. */
    private final com.moovpark.moovparkbackend.services.AiServiceClient aiServiceClient;

    @Override
    @Transactional(readOnly = true)
    public List<AiSuggestedQuestion> getPublic(Integer partnerId, String lang) {
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = resolveSourceLang(partnerId);

        // Clone sang entity mới để tránh dirty-checking ghi đè DB bằng giá trị đã localize.
        return repository.findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partnerId, true).stream()
                .map(q -> {
                    AiSuggestedQuestion dto = new AiSuggestedQuestion();
                    dto.setId(q.getId());
                    dto.setPartnerId(q.getPartnerId());
                    dto.setQuestion(LocalizationHelper.pick(
                            q.getQuestionI18n(), q.getQuestion(), targetLang, sourceLang));
                    dto.setDisplayOrder(q.getDisplayOrder());
                    dto.setIsActive(q.getIsActive());
                    return dto;
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiSuggestedQuestion> getAdmin(Integer partnerId) {
        tenantService.assertCanManageTenantPage(partnerId);
        return repository.findByPartnerIdOrderByDisplayOrderAsc(partnerId);
    }

    @Override
    @Transactional
    public AiSuggestedQuestion create(AiSuggestedQuestion question) {
        tenantService.assertCanManageTenantPage(question.getPartnerId());
        // Enforce trần 5 câu — chặn ở service (single source), không phụ thuộc FE.
        if (repository.countByPartnerId(question.getPartnerId()) >= MAX_QUESTIONS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Đã đạt tối đa " + MAX_QUESTIONS + " câu hỏi gợi ý");
        }
        AiSuggestedQuestion saved = repository.save(question);
        publishTranslate(saved.getId(), saved.getQuestion(), saved.getPartnerId());
        aiServiceClient.invalidateCacheAsync(saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public AiSuggestedQuestion update(Integer id, AiSuggestedQuestion question) {
        AiSuggestedQuestion existing = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Suggested question not found"));
        tenantService.assertCanManageTenantPage(existing.getPartnerId());

        // Chỉ dịch lại khi question thực sự đổi (tránh tốn Azure quota).
        boolean questionChanged = question.getQuestion() != null
                && !question.getQuestion().isBlank()
                && !question.getQuestion().equals(existing.getQuestion());

        if (question.getQuestion() != null) existing.setQuestion(question.getQuestion());
        if (question.getDisplayOrder() != null) existing.setDisplayOrder(question.getDisplayOrder());
        if (question.getIsActive() != null) existing.setIsActive(question.getIsActive());

        AiSuggestedQuestion saved = repository.save(existing);
        if (questionChanged) publishTranslate(saved.getId(), saved.getQuestion(), saved.getPartnerId());
        aiServiceClient.invalidateCacheAsync(saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public void delete(Integer id) {
        AiSuggestedQuestion existing = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Suggested question not found"));
        tenantService.assertCanManageTenantPage(existing.getPartnerId());
        repository.delete(existing);
        aiServiceClient.invalidateCacheAsync(existing.getPartnerId());
    }

    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }

    private void publishTranslate(Integer id, String text, Integer partnerId) {
        if (text == null || text.isBlank()) return;
        // entityType "ai_suggested_question" — route trong TranslationListener.applyI18n.
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "ai_suggested_question", id, "question", text, resolveSourceLang(partnerId), partnerId));
    }
}
