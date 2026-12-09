package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.TranslationJob;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.services.TranslationItem;
import com.moovpark.moovparkbackend.services.TranslationService;
import com.moovpark.moovparkbackend.services.impl.TranslationJobPlanner.Unit;
import com.moovpark.moovparkbackend.utils.TranslationBatching;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chạy một job dịch trên luồng nền: lập danh sách việc → gửi AI service từng lượt → ghi kết quả → cập nhật tiến độ.
 *
 * <p>WHY lượt tuần tự? ai-service đã tự chạy song song các mảnh trong một lượt; chạy thêm nhiều lượt cùng lúc chỉ làm
 * tăng nguy cơ bị DashScope giới hạn tốc độ mà không nhanh hơn đáng kể với việc nền admin chờ vài phút.</p>
 *
 * <p>Lỗi theo lượt, không theo job: một lượt hỏng (AI quá hạn) chỉ đếm vào số lỗi, job vẫn làm tiếp các lượt khác. Chỉ khi
 * {@value #MAX_CONSECUTIVE_FAILURES} lượt liền hỏng (AI service sập hẳn) mới dừng, các việc còn lại tính hỏng để admin bấm lại.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TranslationJobRunner {

    static final int MAX_CONSECUTIVE_FAILURES = 3;

    private final TranslationJobPlanner planner;
    private final TranslationJobStore store;
    private final TranslationService translationService;
    private final TenantLanguageService tenantLanguageService;

    @Async("translationExecutor")
    public void run(Integer jobId) {
        try {
            TranslationJob job = store.markRunning(jobId);
            execute(job);
            store.finish(jobId);
        } catch (Exception e) {
            // Không để job kẹt RUNNING (giữ ổ khóa phạm vi): mọi lỗi bất ngờ đều kết thúc job.
            log.error("TranslationJob #{} crashed", jobId, e);
            store.fail(jobId, "Loi khong mong doi: " + e.getMessage());
        }
    }

    private void execute(TranslationJob job) {
        Integer partnerId = job.getPartnerId();
        List<Unit> work = planner.work(partnerId, job.getTargetLang(), job.getEntityType(), job.getEntityId(), job.getFieldName());

        // Ô quá dài ai-service từ chối cả lượt: loại trước, tính hỏng, để một ô to không kéo cả lượt đi cùng.
        List<Unit> sendable = new ArrayList<>();
        int tooLong = 0;
        for (Unit unit : work) {
            if (unit.field().event().sourceText().length() > TranslationService.MAX_ITEM_CHARS) tooLong++;
            else sendable.add(unit);
        }
        store.setTotal(job.getId(), work.size(), tooLong);
        if (tooLong > 0) {
            store.recordFailed(job.getId(), 0, tooLong + " field dai hon " + TranslationService.MAX_ITEM_CHARS + " ky tu, khong dich duoc");
        }
        if (sendable.isEmpty()) return;

        boolean requiresApproval = partnerId != null && tenantLanguageService.requiresApproval(partnerId);

        // Gom theo (ngôn ngữ nguồn → đích): một lượt chỉ có một cặp ngôn ngữ.
        Map<String, List<Unit>> groups = new LinkedHashMap<>();
        for (Unit unit : sendable) {
            groups.computeIfAbsent(unit.field().sourceLang() + ">" + unit.targetLang(), k -> new ArrayList<>()).add(unit);
        }

        int consecutiveFailures = 0;
        String lastError = null;
        for (List<Unit> group : groups.values()) {
            String source = group.get(0).field().sourceLang();
            String target = group.get(0).targetLang();
            for (List<Unit> batch : TranslationBatching.batch(group, u -> u.field().event().sourceText().length(),
                    TranslationService.MAX_ITEMS_PER_BATCH, TranslationService.MAX_CHARS_PER_BATCH)) {
                if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                    store.recordFailed(job.getId(), batch.size(), "Dung som: AI service loi " + MAX_CONSECUTIVE_FAILURES + " luot lien tiep (" + lastError + ")");
                    continue;
                }
                try {
                    store.applyBatch(job.getId(), batch, translate(source, target, batch), requiresApproval);
                    consecutiveFailures = 0;
                } catch (Exception e) {
                    consecutiveFailures++;
                    lastError = e.getMessage();
                    log.warn("TranslationJob #{} batch {}>{} ({} items) failed: {}", job.getId(), source, target, batch.size(), e.getMessage());
                    store.recordFailed(job.getId(), batch.size(), e.getMessage());
                }
            }
        }
    }

    private Map<String, String> translate(String source, String target, List<Unit> batch) {
        List<TranslationItem> items = new ArrayList<>(batch.size());
        for (int i = 0; i < batch.size(); i++) {
            String text = batch.get(i).field().event().sourceText();
            items.add(new TranslationItem(TranslationJobStore.unitKey(i), text, TranslationBatching.looksLikeHtml(text)));
        }
        return translationService.translateBatch(source, target, items);
    }
}
