package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.models.Faq;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TenantSetting;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import com.moovpark.moovparkbackend.repositories.FaqRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TenantSettingRepository;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.services.TranslationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Listener bat su kien {@link TranslatableContentSavedEvent} → goi Azure dich
 * sang 5 lang con lai → cap nhat field i18n tuong ung.
 *
 * WHY @Async?
 *   → Translate ~300ms-1s. Save flow se cham + giu transaction lau. Xu ly o
 *     thread pool rieng giup save trar ve cho client ngay, i18n cache eventually
 *     consistent.
 *
 * WHY @Transactional rieng?
 *   → Async chay ngoai transaction goc. Update i18n can transaction moi de
 *     persist. readOnly=false vi co write.
 *
 * WHY skip neu source khong doi?
 *   → Listener co the bi trigger nhieu lan (vd save lai theme khong sua intro).
 *     Dich Azure cost tien — skip de tiet kiem.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TranslationListener {

    /** Tat ca lang Moovpark FE ho tro. Source lang se duoc loai khoi list dich. */
    private static final List<String> SUPPORTED_LANGS = List.of("vi", "en", "zh", "th", "id", "ms");

    /** Default source lang khi event khong ke khai. Moovpark home market = VN. */
    private static final String DEFAULT_SOURCE_LANG = "vi";

    private final TranslationService translationService;
    private final PartnerRepository partnerRepository;
    private final TenantSettingRepository tenantSettingRepository;
    private final EventRepository eventRepository;
    private final AcademicProgramRepository programRepository;
    private final CourseRepository courseRepository;
    private final FaqRepository faqRepository;

    /**
     * WHY @TransactionalEventListener(AFTER_COMMIT)?
     *   → Caller publishEvent trong @Transactional method. Neu fire ngay (default
     *     EventListener), listener chay truoc khi outer tx commit → doc tu DB se
     *     thay state cu. AFTER_COMMIT dam bao listener chi chay sau khi save thanh cong.
     *   → Ket hop voi @Async → fire-after-commit, run-on-separate-thread.
     *
     * WHY Propagation.REQUIRES_NEW?
     *   → Spring bat buoc: @TransactionalEventListener fire SAU khi tx goc da commit
     *     → khong con tx active → @Transactional default (REQUIRED) khong co gi de
     *     join. REQUIRES_NEW khoi tao tx moi cho moi event → save i18n bang tx
     *     rieng, isolated voi tx goc.
     */
    @Async("translationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onContentSaved(TranslatableContentSavedEvent event) {
        if (event.sourceText() == null || event.sourceText().isBlank()) {
            log.debug("Skip translate — source text empty for {}#{}", event.entityType(), event.entityId());
            return;
        }

        String fromLang = (event.sourceLang() != null && !event.sourceLang().isBlank())
                ? event.sourceLang()
                : DEFAULT_SOURCE_LANG;

        // Build target list = SUPPORTED \ {fromLang}.
        // WHY loai source: dich text VN sang VN la no-op + ton API quota.
        List<String> toLangs = SUPPORTED_LANGS.stream()
                .filter(l -> !l.equalsIgnoreCase(fromLang))
                .toList();

        Map<String, String> translations = translationService.translateToMany(
                event.sourceText(), fromLang, toLangs);

        if (translations.isEmpty()) {
            log.warn("Translate returned empty for {}#{} field={}",
                    event.entityType(), event.entityId(), event.fieldName());
            return;
        }

        // Bao gom source lang vao map i18n → FE doc 1 cach dong nhat
        // (khong can fallback "neu lang == sourceLang lay raw field").
        Map<String, String> i18n = new HashMap<>(translations);
        i18n.put(fromLang, event.sourceText());

        applyI18n(event, i18n);
    }

    /**
     * Route theo entityType + fieldName → repo dung → set field i18n tuong ung.
     *
     * WHY switch thay vi reflection?
     *   → Chi co 2 entity x 2 field cho pilot. Switch ro rang, type-safe, JIT
     *     inline tot. Reflection se kho debug + lo type-erasure cua Map.
     */
    private void applyI18n(TranslatableContentSavedEvent event, Map<String, String> i18n) {
        switch (event.entityType()) {
            case "partner" -> {
                Partner p = partnerRepository.findById(event.entityId()).orElse(null);
                if (p == null) { warnNotFound("Partner", event); return; }
                if ("introduction".equals(event.fieldName())) {
                    p.setIntroductionI18n(i18n);
                    partnerRepository.save(p);
                    logUpdated("introduction_i18n", "partner", event.entityId(), i18n.size());
                }
            }
            case "tenant_setting" -> {
                TenantSetting ts = tenantSettingRepository.findById(event.entityId()).orElse(null);
                if (ts == null) { warnNotFound("TenantSetting", event); return; }
                if ("slogan".equals(event.fieldName())) {
                    ts.setSloganI18n(i18n);
                    tenantSettingRepository.save(ts);
                    logUpdated("slogan_i18n", "tenant_setting", event.entityId(), i18n.size());
                }
            }
            case "event" -> {
                Event e = eventRepository.findById(event.entityId()).orElse(null);
                if (e == null) { warnNotFound("Event", event); return; }
                switch (event.fieldName()) {
                    case "title" -> { e.setTitleI18n(i18n); eventRepository.save(e); logUpdated("title_i18n", "event", event.entityId(), i18n.size()); }
                    case "description" -> { e.setDescriptionI18n(i18n); eventRepository.save(e); logUpdated("description_i18n", "event", event.entityId(), i18n.size()); }
                    default -> log.warn("Unknown field '{}' on event", event.fieldName());
                }
            }
            case "academic_program" -> {
                AcademicProgram ap = programRepository.findById(event.entityId()).orElse(null);
                if (ap == null) { warnNotFound("AcademicProgram", event); return; }
                switch (event.fieldName()) {
                    case "name" -> { ap.setNameI18n(i18n); programRepository.save(ap); logUpdated("name_i18n", "academic_program", event.entityId(), i18n.size()); }
                    case "description" -> { ap.setDescriptionI18n(i18n); programRepository.save(ap); logUpdated("description_i18n", "academic_program", event.entityId(), i18n.size()); }
                    default -> log.warn("Unknown field '{}' on academic_program", event.fieldName());
                }
            }
            case "course" -> {
                Course c = courseRepository.findById(event.entityId()).orElse(null);
                if (c == null) { warnNotFound("Course", event); return; }
                if ("title".equals(event.fieldName())) {
                    c.setTitleI18n(i18n);
                    courseRepository.save(c);
                    logUpdated("title_i18n", "course", event.entityId(), i18n.size());
                }
            }
            case "faq" -> {
                Faq f = faqRepository.findById(event.entityId()).orElse(null);
                if (f == null) { warnNotFound("Faq", event); return; }
                switch (event.fieldName()) {
                    case "question" -> { f.setQuestionI18n(i18n); faqRepository.save(f); logUpdated("question_i18n", "faq", event.entityId(), i18n.size()); }
                    case "answer" -> { f.setAnswerI18n(i18n); faqRepository.save(f); logUpdated("answer_i18n", "faq", event.entityId(), i18n.size()); }
                    default -> log.warn("Unknown field '{}' on faq", event.fieldName());
                }
            }
            default -> log.warn("Unknown entityType '{}' in TranslatableContentSavedEvent",
                    event.entityType());
        }
    }

    private void warnNotFound(String entity, TranslatableContentSavedEvent ev) {
        log.warn("{} #{} not found when applying i18n field={}", entity, ev.entityId(), ev.fieldName());
    }

    private void logUpdated(String column, String entity, Integer id, int langs) {
        log.info("Updated {} for {} #{} ({} langs)", column, entity, id, langs);
    }
}
