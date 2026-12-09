package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TranslationReviewRepository;
import com.moovpark.moovparkbackend.services.SystemTranslationCatalog;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.services.TenantTranslationCatalog;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import com.moovpark.moovparkbackend.utils.TranslationFreshness;
import com.moovpark.moovparkbackend.utils.TranslationFreshness.State;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Trả lời "nội dung của phạm vi này đã dịch tới đâu" và "còn việc gì để dịch".
 *
 * <p>Một nguồn dữ liệu cho cả hai việc (bảng trạng thái hiển thị cho admin và danh sách việc của job) để con số admin
 * thấy luôn đúng bằng số field job sẽ dịch.</p>
 *
 * <p>Phạm vi: {@code partnerId} khác null = nội dung một tenant (kể cả chi nhánh con), null = nội dung hệ thống
 * (Academy, gói dịch vụ).</p>
 */
@Component
@RequiredArgsConstructor
public class TranslationJobPlanner {

    /** Khi cả event lẫn partner đều không có ngôn ngữ nguồn: giữ đúng hướng dịch mà pipeline cũ đã dùng. */
    static final String DEFAULT_SOURCE_LANG = "vi";

    private final TenantTranslationCatalog tenantCatalog;
    private final SystemTranslationCatalog systemCatalog;
    private final TranslationReviewRepository reviewRepository;
    private final PartnerRepository partnerRepository;
    private final TranslationListener translationListener;
    private final TenantLanguageService tenantLanguageService;

    /**
     * Một field dịch được cùng bản dịch hiện có của nó.
     *
     * @param translations bản dịch đang hiển thị HỢP với bản nháp chờ duyệt (bản nháp cũng tính là "đã dịch")
     * @param review       hàng review của field, null nếu chưa từng qua pipeline dịch
     */
    public record Field(TranslatableContentSavedEvent event, String sourceLang,
                        Map<String, String> translations, TranslationReview review) {
        public State state(String lang) {
            return TranslationFreshness.stateOf(lang, sourceLang, event.sourceText(), translations, review);
        }
    }

    /** Một việc cần làm: dịch {@code field} sang {@code targetLang}. */
    public record Unit(Field field, String targetLang) {}

    public record LangStatus(String lang, boolean enabled, boolean source, int total, int missing, int stale, int fresh) {}

    @Transactional(readOnly = true)
    public List<Field> fields(Integer partnerId) {
        List<TranslatableContentSavedEvent> events = partnerId == null ? systemCatalog.scan() : tenantCatalog.scan(partnerId);
        Map<String, TranslationReview> reviews = loadReviews(partnerId, events);
        Map<Integer, String> partnerSourceLang = new HashMap<>();

        List<Field> out = new ArrayList<>(events.size());
        for (TranslatableContentSavedEvent event : events) {
            TranslationReview review = reviews.get(keyOf(event.entityType(), event.entityId(), event.fieldName()));
            Map<String, String> translations = new HashMap<>(
                    Objects.requireNonNullElse(
                            translationListener.readCurrentI18n(event.entityType(), event.entityId(), event.fieldName()), Map.of()));
            if (review != null && review.getDraftI18n() != null) translations.putAll(review.getDraftI18n());
            out.add(new Field(event, sourceLangOf(event, partnerSourceLang), translations, review));
        }
        return out;
    }

    /** Số liệu từng ngôn ngữ trong 8 ngôn ngữ hỗ trợ: tổng field cần dịch sang nó, bao nhiêu thiếu/lỗi thời/đủ. */
    @Transactional(readOnly = true)
    public List<LangStatus> statuses(Integer partnerId) {
        List<Field> fields = fields(partnerId);
        Set<String> enabled = partnerId == null
                ? new HashSet<>(LanguageResolver.supportedLangs())
                : new HashSet<>(tenantLanguageService.enabledLangsFor(partnerId));
        String tenantSource = partnerId == null ? null : sourceLangFor(partnerId);

        List<LangStatus> out = new ArrayList<>();
        for (String lang : LanguageResolver.supportedLangs()) {
            int total = 0, missing = 0, stale = 0, fresh = 0;
            for (Field field : fields) {
                // Field viết bằng chính ngôn ngữ này thì không có gì để dịch.
                if (lang.equals(field.sourceLang())) continue;
                total++;
                switch (field.state(lang)) {
                    case MISSING -> missing++;
                    case STALE -> stale++;
                    case FRESH -> fresh++;
                }
            }
            out.add(new LangStatus(lang, enabled.contains(lang), lang.equals(tenantSource), total, missing, stale, fresh));
        }
        return out;
    }

    /**
     * Việc cần làm: field × ngôn ngữ đang THIẾU hoặc LỖI THỜI.
     *
     * @param targetLang null = mọi ngôn ngữ dịch của phạm vi (tenant: ngôn ngữ đã bật; hệ thống: cả 8)
     * @param entityType null = cả phạm vi; khác null cùng {@code entityId}/{@code fieldName} = chỉ một field
     */
    @Transactional(readOnly = true)
    public List<Unit> work(Integer partnerId, String targetLang, String entityType, Integer entityId, String fieldName) {
        List<String> langs = targetLang != null
                ? List.of(targetLang)
                : partnerId == null ? LanguageResolver.supportedLangs() : tenantLanguageService.enabledLangsFor(partnerId);

        List<Unit> out = new ArrayList<>();
        for (Field field : fields(partnerId)) {
            TranslatableContentSavedEvent e = field.event();
            if (entityType != null && !(entityType.equals(e.entityType()) && Objects.equals(entityId, e.entityId())
                    && Objects.equals(fieldName, e.fieldName()))) {
                continue;
            }
            for (String lang : langs) {
                if (lang.equals(field.sourceLang())) continue;
                if (field.state(lang) != State.FRESH) out.add(new Unit(field, lang));
            }
        }
        return out;
    }

    /** Ngôn ngữ nguồn của tenant (ngôn ngữ đứng đầu danh sách đã bật). */
    public String sourceLangFor(Integer partnerId) {
        return tenantLanguageService.enabledLangsFor(partnerId).get(0);
    }

    private Map<String, TranslationReview> loadReviews(Integer partnerId, List<TranslatableContentSavedEvent> events) {
        List<TranslationReview> rows;
        if (partnerId == null) {
            // Nội dung hệ thống không gắn tenant: lọc theo loại entity.
            rows = reviewRepository.findByEntityTypeIn(
                    events.stream().map(TranslatableContentSavedEvent::entityType).collect(Collectors.toSet()));
        } else {
            // Catalog của root gộp cả chi nhánh con, hàng review nằm ở partner của từng chi nhánh.
            Set<Integer> partnerIds = events.stream().map(TranslatableContentSavedEvent::partnerId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            partnerIds.add(partnerId);
            rows = reviewRepository.findByPartnerIdIn(partnerIds);
        }
        Map<String, TranslationReview> byKey = new HashMap<>();
        for (TranslationReview row : rows) {
            byKey.put(keyOf(row.getEntityType(), row.getEntityId(), row.getFieldName()), row);
        }
        return byKey;
    }

    private String sourceLangOf(TranslatableContentSavedEvent event, Map<Integer, String> partnerCache) {
        if (event.sourceLang() != null && !event.sourceLang().isBlank()) return event.sourceLang().trim().toLowerCase();
        if (event.partnerId() == null) return DEFAULT_SOURCE_LANG;
        return partnerCache.computeIfAbsent(event.partnerId(), id -> partnerRepository.findById(id)
                .map(Partner::getSourceLang)
                .filter(s -> s != null && !s.isBlank())
                .map(s -> s.trim().toLowerCase())
                .orElse(DEFAULT_SOURCE_LANG));
    }

    static String keyOf(String entityType, Integer entityId, String fieldName) {
        return entityType + ":" + entityId + ":" + fieldName;
    }
}
