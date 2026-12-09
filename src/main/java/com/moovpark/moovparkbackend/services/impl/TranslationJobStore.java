package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.TranslationJob;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.enums.TranslationJobStatus;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.repositories.TranslationJobRepository;
import com.moovpark.moovparkbackend.repositories.TranslationReviewRepository;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.services.impl.TranslationJobPlanner.Unit;
import com.moovpark.moovparkbackend.utils.TranslationFreshness;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mọi thao tác GHI của job dịch, mỗi method một transaction.
 *
 * <p>WHY tách khỏi {@link TranslationJobRunner}? Runner chạy lâu trên luồng nền và gọi AI service giữa các lần ghi:
 * giữ một transaction mở suốt thời gian đó là giữ kết nối DB hàng phút. Ghi theo từng lượt (tối đa 40 field), tiến độ
 * cập nhật cùng transaction với bản dịch nên admin không bao giờ thấy "đã dịch 30" khi DB mới ghi 20. Và vì là bean riêng
 * nên {@code @Transactional} có hiệu lực (gọi method cùng class thì Spring không bọc transaction).</p>
 */
@Component
@Slf4j
public class TranslationJobStore {

    /** Không có tiến độ quá lâu = luồng chạy nền đã chết (backend khởi động lại giữa chừng). Một lượt gọi AI tối đa ~70s. */
    static final java.time.Duration STALE_AFTER = java.time.Duration.ofMinutes(5);

    private final TranslationJobRepository jobRepository;
    private final TranslationReviewRepository reviewRepository;
    private final TranslationListener translationListener;
    private final TransactionTemplate perUnit;

    public TranslationJobStore(TranslationJobRepository jobRepository, TranslationReviewRepository reviewRepository,
                               TranslationListener translationListener, PlatformTransactionManager transactionManager) {
        this.jobRepository = jobRepository;
        this.reviewRepository = reviewRepository;
        this.translationListener = translationListener;
        this.perUnit = new TransactionTemplate(transactionManager);
        this.perUnit.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional
    public TranslationJob create(Integer partnerId, String targetLang, String entityType, Integer entityId,
                                 String fieldName, Integer createdBy) {
        // saveAndFlush: index unique ux_translation_jobs_active bắn lỗi ngay đây (hai người bấm cùng lúc), không đợi commit.
        return jobRepository.saveAndFlush(TranslationJob.builder()
                .partnerId(partnerId).targetLang(targetLang)
                .entityType(entityType).entityId(entityId).fieldName(fieldName)
                .createdBy(createdBy).build());
    }

    /** Giải phóng "ổ khóa" của phạm vi nếu job đang giữ nó đã chết. @return số job được giải phóng. */
    @Transactional
    public int expireStale(Integer partnerId) {
        LocalDateTime cutoff = LocalDateTime.now().minus(STALE_AFTER);
        int expired = 0;
        for (TranslationJob job : jobRepository.findActive(partnerId, List.of(TranslationJobStatus.QUEUED, TranslationJobStatus.RUNNING))) {
            LocalDateTime last = job.getUpdatedAt() != null ? job.getUpdatedAt() : job.getCreatedAt();
            if (last != null && last.isBefore(cutoff)) {
                finishWith(job, TranslationJobStatus.FAILED, "Job bi ngat (khong co tien do trong " + STALE_AFTER.toMinutes() + " phut)");
                expired++;
            }
        }
        return expired;
    }

    @Transactional
    public TranslationJob markRunning(Integer jobId) {
        TranslationJob job = jobRepository.findById(jobId).orElseThrow();
        job.setStatus(TranslationJobStatus.RUNNING);
        return jobRepository.save(job);
    }

    /** @param failedUpFront ô bị loại trước khi gửi (vd quá dài): tính hỏng ngay để tổng khớp done + failed. */
    @Transactional
    public void setTotal(Integer jobId, int total, int failedUpFront) {
        TranslationJob job = jobRepository.findById(jobId).orElseThrow();
        job.setTotal(total);
        job.setFailed(failedUpFront);
        jobRepository.save(job);
    }

    /**
     * Ghi một lượt kết quả, MỖI FIELD MỘT TRANSACTION, rồi cập nhật tiến độ.
     *
     * <p>WHY không gói cả lượt vào một transaction (cách làm đầu tiên)? Các repository của entity con
     * ({@code updateTitleI18n...}) là truy vấn {@code @Modifying(clearAutomatically = true)}: chúng xoá persistence context
     * sau khi chạy. Entity ghi bằng {@code save()} (Partner, TenantSetting...) chỉ được flush lúc commit, nên một field FAQ
     * ghi sau đó làm MẤT thay đổi chưa flush của field Partner ghi trước đó trong cùng transaction: job báo "xong" mà bản dịch
     * không vào DB (test {@code TranslationJobIT} bắt được). Một transaction cho mỗi field loại hẳn lớp lỗi này, và một field
     * lỗi cũng không kéo cả lượt rollback theo.</p>
     *
     * @param units      các việc đã gửi, đúng thứ tự khoá {@code u0..un}
     * @param translated khoá → bản dịch, chỉ gồm ô dịch được; ô vắng mặt tính hỏng
     */
    public void applyBatch(Integer jobId, List<Unit> units, Map<String, String> translated, boolean requiresApproval) {
        Integer createdBy = perUnit.execute(status -> jobRepository.findById(jobId).orElseThrow().getCreatedBy());
        int ok = 0;
        String firstError = null;
        for (int i = 0; i < units.size(); i++) {
            String text = translated.get(unitKey(i));
            if (text == null) continue;
            Unit unit = units.get(i);
            try {
                perUnit.executeWithoutResult(status -> writeField(createdBy, unit, text, requiresApproval));
                ok++;
            } catch (RuntimeException e) {
                TranslatableContentSavedEvent ev = unit.field().event();
                log.warn("TranslationJob #{} could not store {}#{}.{} -> {}: {}", jobId, ev.entityType(), ev.entityId(),
                        ev.fieldName(), unit.targetLang(), e.getMessage());
                if (firstError == null) firstError = e.getMessage();
            }
        }
        int done = ok;
        String error = firstError;
        perUnit.executeWithoutResult(status -> {
            TranslationJob job = jobRepository.findById(jobId).orElseThrow();
            job.setDone(job.getDone() + done);
            job.setFailed(job.getFailed() + (units.size() - done));
            if (job.getError() == null && error != null) job.setError(truncate(error));
            jobRepository.save(job);
        });
    }

    /** Cả lượt hỏng (AI service sập/quá hạn). */
    @Transactional
    public void recordFailed(Integer jobId, int count, String error) {
        TranslationJob job = jobRepository.findById(jobId).orElseThrow();
        job.setFailed(job.getFailed() + count);
        if (job.getError() == null && error != null) job.setError(truncate(error));
        jobRepository.save(job);
    }

    /** Kết thúc bình thường: trạng thái suy ra từ bộ đếm. */
    @Transactional
    public void finish(Integer jobId) {
        TranslationJob job = jobRepository.findById(jobId).orElseThrow();
        TranslationJobStatus status;
        if (job.getFailed() == 0) status = TranslationJobStatus.DONE;
        else if (job.getDone() == 0) status = TranslationJobStatus.FAILED;
        else status = TranslationJobStatus.PARTIAL;
        finishWith(job, status, job.getError());
    }

    /** Kết thúc do lỗi bất ngờ. */
    @Transactional
    public void fail(Integer jobId, String error) {
        jobRepository.findById(jobId).ifPresent(job -> finishWith(job, TranslationJobStatus.FAILED, error));
    }

    static String unitKey(int index) {
        return "u" + index;
    }

    private void finishWith(TranslationJob job, TranslationJobStatus status, String error) {
        job.setStatus(status);
        job.setFinishedAt(LocalDateTime.now());
        if (error != null) job.setError(truncate(error));
        jobRepository.save(job);
        log.info("TranslationJob #{} {} (partner={}, lang={}): {}/{} ok, {} failed", job.getId(), status,
                job.getPartnerId(), job.getTargetLang(), job.getDone(), job.getTotal(), job.getFailed());
    }

    /**
     * Ghi một bản dịch vào cột {@code *_i18n} của entity (hoặc vào bản nháp nếu tenant bật cổng duyệt) và cập nhật hàng review.
     *
     * <p>Bản gốc KHÔNG được ghi ở đây: nó do listener giữ đồng bộ mỗi lần lưu. Job chạy hàng phút nên bản gốc trong
     * kế hoạch có thể đã cũ; ghi nó vào là ghi đè bản mới nhất của tenant. Chỉ khi cột chưa có khoá ngôn ngữ nguồn
     * (dữ liệu seed) mới thêm vào để FE đọc đồng nhất.</p>
     *
     * <p>Cổng duyệt BẬT: bản nháp là bản đầy đủ (đang hiển thị + nháp cũ + bản vừa dịch) vì lúc duyệt cả map được ghi đè
     * vào entity; nháp thiếu ngôn ngữ nào thì duyệt xong ngôn ngữ đó biến mất.</p>
     */
    private void writeField(Integer createdBy, Unit unit, String text, boolean requiresApproval) {
        TranslatableContentSavedEvent e = unit.field().event();
        String sourceLang = unit.field().sourceLang();
        String target = unit.targetLang();

        Map<String, String> live = new HashMap<>(
                translationListener.readCurrentI18n(e.entityType(), e.entityId(), e.fieldName()));
        TranslationReview row = reviewRepository
                .findByEntityTypeAndEntityIdAndFieldName(e.entityType(), e.entityId(), e.fieldName()).orElse(null);
        Map<String, String> draft = row == null ? null : row.getDraftI18n();

        Map<String, String> merged = new HashMap<>(live);
        if (draft != null) merged.putAll(draft);
        merged.put(target, text);
        merged.putIfAbsent(sourceLang, e.sourceText());

        Set<String> langsBefore = new HashSet<>(live.keySet());
        if (draft != null) langsBefore.addAll(draft.keySet());
        langsBefore.remove(sourceLang);
        Map<String, String> hashes = TranslationFreshness.nextHashes(row, sourceLang, e.sourceText(), langsBefore, List.of(target));

        if (!requiresApproval) {
            translationListener.writeI18n(e.entityType(), e.entityId(), e.fieldName(), merged, e.partnerId());
        }

        TranslationReview row2 = row != null ? row : TranslationReview.builder()
                .entityType(e.entityType()).entityId(e.entityId()).fieldName(e.fieldName()).build();
        row2.setPartnerId(e.partnerId());
        row2.setSourceLang(sourceLang);
        row2.setSourceText(e.sourceText());
        // NEEDS_REVIEW cả khi cổng duyệt tắt: admin vẫn thấy bản máy dịch ở trang duyệt để soát/sửa (hành vi cũ).
        row2.setStatus(TranslationStatus.NEEDS_REVIEW);
        row2.setDraftI18n(requiresApproval ? merged : null);
        row2.setTranslatedHashes(hashes);
        row2.setReviewedAt(null);
        row2.setReviewedBy(null);
        // Người bấm dịch là người "nộp" nếu hàng chưa có ai: từ chối bản dịch sẽ báo cho họ.
        if (row2.getSubmittedByUserId() == null) row2.setSubmittedByUserId(createdBy);
        reviewRepository.save(row2);
    }

    private static String truncate(String s) {
        return s.length() <= 1000 ? s : s.substring(0, 1000);
    }
}
