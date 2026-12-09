package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.TranslationJobResponse;
import com.moovpark.moovparkbackend.dto.response.TranslationStatusResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TranslationJob;
import com.moovpark.moovparkbackend.models.enums.TranslationJobStatus;
import com.moovpark.moovparkbackend.repositories.TranslationJobRepository;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.services.TranslationJobService;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Không đánh {@code @Transactional}: tạo job phải COMMIT trước khi luồng nền chạy (luồng nền đọc job theo id từ DB), và
 * lỗi trùng index unique phải thoát ra ngoài transaction để chuyển thành 409. Mỗi bước ghi nằm ở {@link TranslationJobStore}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TranslationJobServiceImpl implements TranslationJobService {

    private static final List<TranslationJobStatus> ACTIVE = List.of(TranslationJobStatus.QUEUED, TranslationJobStatus.RUNNING);

    private final TranslationJobRepository jobRepository;
    private final TranslationJobStore store;
    private final TranslationJobRunner runner;
    private final TranslationJobPlanner planner;
    private final TenantLanguageService tenantLanguageService;

    @Override
    public TranslationStatusResponse status(Integer partnerId) {
        // Job chết (backend khởi động lại giữa chừng) không được giữ nút "Dịch" bị khóa mãi.
        store.expireStale(partnerId);

        List<TranslationStatusResponse.LangStatus> languages = planner.statuses(partnerId).stream()
                .map(s -> new TranslationStatusResponse.LangStatus(s.lang(), s.enabled(), s.source(), s.total(), s.missing(), s.stale(), s.fresh()))
                .toList();
        Optional<TranslationJob> active = jobRepository.findActive(partnerId, ACTIVE).stream().findFirst();
        Optional<TranslationJob> last = jobRepository.findRecent(partnerId, PageRequest.of(0, 1)).stream().findFirst();

        return new TranslationStatusResponse(
                partnerId == null ? null : planner.sourceLangFor(partnerId),
                partnerId != null && tenantLanguageService.requiresApproval(partnerId),
                languages,
                active.map(TranslationJobResponse::from).orElse(null),
                last.map(TranslationJobResponse::from).orElse(null));
    }

    @Override
    public TranslationJobResponse start(Integer partnerId, String targetLang, Integer userId) {
        String lang = targetLang == null ? "" : targetLang.trim().toLowerCase();
        if (!LanguageResolver.supportedLangs().contains(lang)) {
            throw new BusinessException("Ngôn ngữ không được hỗ trợ: " + targetLang);
        }
        if (partnerId != null && lang.equals(planner.sourceLangFor(partnerId))) {
            throw new BusinessException("Đây là ngôn ngữ gốc của nội dung, không cần dịch.");
        }
        return launch(partnerId, lang, null, null, null, userId);
    }

    @Override
    public TranslationJobResponse startForField(Integer partnerId, String entityType, Integer entityId, String fieldName, Integer userId) {
        return launch(partnerId, null, entityType, entityId, fieldName, userId);
    }

    @Override
    public TranslationJobResponse get(Integer jobId) {
        return jobRepository.findById(jobId)
                .map(TranslationJobResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("TranslationJob not found: " + jobId));
    }

    private TranslationJobResponse launch(Integer partnerId, String targetLang, String entityType, Integer entityId,
                                          String fieldName, Integer userId) {
        store.expireStale(partnerId);
        if (!jobRepository.findActive(partnerId, ACTIVE).isEmpty()) throw running();

        // Bấm dịch = đồng ý bật ngôn ngữ cho khách, nếu không bản dịch xong cũng không hiện ở đâu.
        if (partnerId != null && targetLang != null) tenantLanguageService.ensureEnabled(partnerId, targetLang);

        TranslationJob job;
        try {
            job = store.create(partnerId, targetLang, entityType, entityId, fieldName, userId);
        } catch (DataIntegrityViolationException e) {
            // Hai người bấm cùng lúc: index unique ux_translation_jobs_active cho một người thắng.
            throw running();
        }
        runner.run(job.getId());
        log.info("TranslationJob #{} queued (partner={}, lang={}, field={}#{}.{})", job.getId(), partnerId, targetLang,
                entityType, entityId, fieldName);
        return TranslationJobResponse.from(job);
    }

    private static ConflictException running() {
        return new ConflictException("TRANSLATION_JOB_RUNNING", "Đang có một lượt dịch chạy. Hãy đợi lượt đó xong rồi bấm lại.");
    }
}
