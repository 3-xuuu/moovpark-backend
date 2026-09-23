package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import com.moovpark.moovparkbackend.models.AcademyCourse;
import com.moovpark.moovparkbackend.models.AcademyLesson;
import com.moovpark.moovparkbackend.models.AcademyModule;
import com.moovpark.moovparkbackend.models.AcademyQuiz;
import com.moovpark.moovparkbackend.models.AcademyQuizQuestion;
import com.moovpark.moovparkbackend.repositories.AcademyCourseRepository;
import com.moovpark.moovparkbackend.repositories.AcademyLessonRepository;
import com.moovpark.moovparkbackend.repositories.AcademyModuleRepository;
import com.moovpark.moovparkbackend.repositories.AcademyQuizQuestionRepository;
import com.moovpark.moovparkbackend.repositories.AcademyQuizRepository;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import com.moovpark.moovparkbackend.repositories.FaqRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TenantSettingRepository;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.services.TranslationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/translate")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Translation", description = "Azure Text Translation APIs")
public class TranslationController {

    private final TranslationService translationService;
    private final PartnerRepository partnerRepository;
    private final TenantSettingRepository tenantSettingRepository;
    private final EventRepository eventRepository;
    private final AcademicProgramRepository programRepository;
    private final CourseRepository courseRepository;
    private final FaqRepository faqRepository;
    private final AcademyCourseRepository academyCourseRepository;
    private final AcademyModuleRepository academyModuleRepository;
    private final AcademyLessonRepository academyLessonRepository;
    private final AcademyQuizRepository academyQuizRepository;
    private final AcademyQuizQuestionRepository academyQuizQuestionRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    // Academy là nội dung hệ thống dùng chung, không thuộc cấu hình ngôn ngữ của
    // một tenant cụ thể. Vì vậy backfill phải phủ mọi ngôn ngữ Academy UI hỗ trợ.
    private static final Set<String> ACADEMY_LANGS = Set.copyOf(LanguageResolver.supportedLangs());

    @Operation(summary = "Translate single text to target language (e.g., 'en', 'vi')")
    @GetMapping
    public ResponseEntity<?> translate(@RequestParam String text, @RequestParam String lang) {
        String translatedText = translationService.translateText(text, lang);
        return ResponseEntity.ok(Map.of("translatedText", translatedText));
    }

    @Operation(summary = "Translate multiple texts to target language")
    @PostMapping("/multiple")
    public ResponseEntity<?> translateMultiple(@RequestBody TranslateMultipleRequest request) {
        if (request.texts == null || request.texts.isEmpty() || request.lang == null || request.lang.isEmpty()) {
            return ResponseEntity.badRequest().body("Danh sách văn bản hoặc ngôn ngữ không hợp lệ.");
        }

        Map<String, String> translations = translationService.translateMultipleTexts(request.texts, request.lang);
        return ResponseEntity.ok(translations);
    }

    public record TranslateMultipleRequest(List<String> texts, String lang) {}

    // ==========================================
    // BACKFILL — chay 1 lan dich data cu cho i18n cache
    // ==========================================

    /**
     * Backfill i18n cho cac field translatable cua tenant (introduction + slogan).
     *
     * WHY can endpoint nay?
     *   → Migration them column i18n moi → data cu chua co dich. Listener auto-translate
     *     chi fire khi user re-save. Endpoint nay rai event cho moi row "missing i18n"
     *     → listener pick up va dich → san sang phuc vu visitor.
     *
     * WHY dryRun param?
     *   → Production data lon → admin can biet so luong row se trigger translate
     *     truoc khi tieu API quota. dryRun=true chi count, khong fire event.
     *
     * WHY chi SYSTEM_ADMIN?
     *   → Backfill ton Azure quota. Chi role cao nhat moi co quyen trigger.
     */
    @Operation(summary = "Backfill i18n cho tenant content (SYSTEM_ADMIN only)")
    @PostMapping("/backfill")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Transactional
    public ResponseEntity<?> backfill(@RequestParam(defaultValue = "true") boolean dryRun) {
        AtomicInteger introCount = new AtomicInteger();
        AtomicInteger sloganCount = new AtomicInteger();
        AtomicInteger eventTitleCount = new AtomicInteger();
        AtomicInteger eventDescCount = new AtomicInteger();
        AtomicInteger programNameCount = new AtomicInteger();
        AtomicInteger programDescCount = new AtomicInteger();
        AtomicInteger courseTitleCount = new AtomicInteger();
        AtomicInteger faqQuestionCount = new AtomicInteger();
        AtomicInteger faqAnswerCount = new AtomicInteger();

        // Partner.introduction: row nao co intro != blank ma i18n null/empty.
        partnerRepository.findAll().forEach(p -> {
            if (p.getIntroduction() == null || p.getIntroduction().isBlank()) return;
            if (p.getIntroductionI18n() != null && !p.getIntroductionI18n().isEmpty()) return;
            introCount.incrementAndGet();
            if (!dryRun) {
                eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "partner", p.getId(), "introduction",
                        p.getIntroduction(), p.getSourceLang(), p.getId()));
            }
        });

        // TenantSetting.slogan: tuong tu.
        tenantSettingRepository.findAll().forEach(ts -> {
            if (ts.getSlogan() == null || ts.getSlogan().isBlank()) return;
            if (ts.getSloganI18n() != null && !ts.getSloganI18n().isEmpty()) return;
            sloganCount.incrementAndGet();
            if (!dryRun) {
                // Source lang = tu Partner cha (TenantSetting khong co sourceLang rieng).
                String srcLang = partnerRepository.findById(ts.getPartnerId())
                        .map(p -> p.getSourceLang()).orElse(null);
                eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "tenant_setting", ts.getId(), "slogan",
                        ts.getSlogan(), srcLang, ts.getPartnerId()));
            }
        });

        // Event.title + description
        eventRepository.findAll().forEach(e -> {
            String srcLang = partnerRepository.findById(e.getPartnerId()).map(p -> p.getSourceLang()).orElse(null);
            if (e.getTitle() != null && !e.getTitle().isBlank()
                    && (e.getTitleI18n() == null || e.getTitleI18n().isEmpty())) {
                eventTitleCount.incrementAndGet();
                if (!dryRun) eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "event", e.getId(), "title", e.getTitle(), srcLang, e.getPartnerId()));
            }
            if (e.getDescription() != null && !e.getDescription().isBlank()
                    && (e.getDescriptionI18n() == null || e.getDescriptionI18n().isEmpty())) {
                eventDescCount.incrementAndGet();
                if (!dryRun) eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "event", e.getId(), "description", e.getDescription(), srcLang, e.getPartnerId()));
            }
        });

        // AcademicProgram.name + description
        programRepository.findAll().forEach(ap -> {
            String srcLang = partnerRepository.findById(ap.getPartnerId()).map(p -> p.getSourceLang()).orElse(null);
            if (ap.getName() != null && !ap.getName().isBlank()
                    && (ap.getNameI18n() == null || ap.getNameI18n().isEmpty())) {
                programNameCount.incrementAndGet();
                if (!dryRun) eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "academic_program", ap.getId(), "name", ap.getName(), srcLang, ap.getPartnerId()));
            }
            if (ap.getDescription() != null && !ap.getDescription().isBlank()
                    && (ap.getDescriptionI18n() == null || ap.getDescriptionI18n().isEmpty())) {
                programDescCount.incrementAndGet();
                if (!dryRun) eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "academic_program", ap.getId(), "description", ap.getDescription(), srcLang, ap.getPartnerId()));
            }
        });

        // Course.title
        courseRepository.findAll().forEach(c -> {
            if (c.getTitle() == null || c.getTitle().isBlank()) return;
            if (c.getTitleI18n() != null && !c.getTitleI18n().isEmpty()) return;
            courseTitleCount.incrementAndGet();
            if (!dryRun) {
                String srcLang = partnerRepository.findById(c.getPartnerId()).map(p -> p.getSourceLang()).orElse(null);
                eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "course", c.getId(), "title", c.getTitle(), srcLang, c.getPartnerId()));
            }
        });

        // Faq.question + answer
        faqRepository.findAll().forEach(f -> {
            String srcLang = partnerRepository.findById(f.getPartnerId()).map(p -> p.getSourceLang()).orElse(null);
            if (f.getQuestion() != null && !f.getQuestion().isBlank()
                    && (f.getQuestionI18n() == null || f.getQuestionI18n().isEmpty())) {
                faqQuestionCount.incrementAndGet();
                if (!dryRun) eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "faq", f.getId(), "question", f.getQuestion(), srcLang, f.getPartnerId()));
            }
            if (f.getAnswer() != null && !f.getAnswer().isBlank()
                    && (f.getAnswerI18n() == null || f.getAnswerI18n().isEmpty())) {
                faqAnswerCount.incrementAndGet();
                if (!dryRun) eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "faq", f.getId(), "answer", f.getAnswer(), srcLang, f.getPartnerId()));
            }
        });

        log.info("Translation backfill (dryRun={}): partner.intro={}, slogan={}, event.title={}, event.desc={}, " +
                        "program.name={}, program.desc={}, course.title={}, faq.q={}, faq.a={}",
                dryRun, introCount.get(), sloganCount.get(),
                eventTitleCount.get(), eventDescCount.get(),
                programNameCount.get(), programDescCount.get(),
                courseTitleCount.get(),
                faqQuestionCount.get(), faqAnswerCount.get());

        // WHY HashMap thay vi Map.of?
        //   → Map.of overload toi da 10 entry. Co 11 → compile error. HashMap khong gioi han.
        Map<String, Object> body = new HashMap<>();
        body.put("dryRun", dryRun);
        body.put("partnerIntroduction", introCount.get());
        body.put("tenantSettingSlogan", sloganCount.get());
        body.put("eventTitle", eventTitleCount.get());
        body.put("eventDescription", eventDescCount.get());
        body.put("programName", programNameCount.get());
        body.put("programDescription", programDescCount.get());
        body.put("courseTitle", courseTitleCount.get());
        body.put("faqQuestion", faqQuestionCount.get());
        body.put("faqAnswer", faqAnswerCount.get());
        body.put("message", dryRun
                ? "Dry run — set ?dryRun=false de fire event."
                : "Events da publish. i18n se duoc cap nhat asynchronously.");
        return ResponseEntity.ok(body);
    }

    /**
     * Backfill all Academy translatable fields that do not yet contain all six
     * supported languages. SQL seeds only carry the source language and cannot
     * publish Spring events, so checking merely for an empty map would silently
     * skip exactly those rows.
     */
    @Operation(summary = "Backfill i18n cho Academy (SYSTEM_ADMIN only)")
    @PostMapping("/backfill-academy")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Transactional
    public ResponseEntity<?> backfillAcademy(@RequestParam(defaultValue = "true") boolean dryRun) {
        List<AcademyCourse> courses = academyCourseRepository.findAll();
        Map<Integer, AcademyCourse> courseById = courses.stream()
                .collect(Collectors.toMap(AcademyCourse::getId, c -> c));

        List<AcademyModule> modules = academyModuleRepository.findAll();
        Map<Integer, AcademyModule> moduleById = modules.stream()
                .collect(Collectors.toMap(AcademyModule::getId, m -> m));

        List<AcademyLesson> lessons = academyLessonRepository.findAll();
        Map<Integer, AcademyLesson> lessonById = lessons.stream()
                .collect(Collectors.toMap(AcademyLesson::getId, l -> l));

        List<AcademyQuiz> quizzes = academyQuizRepository.findAll();
        Map<Integer, AcademyQuiz> quizById = quizzes.stream()
                .collect(Collectors.toMap(AcademyQuiz::getId, q -> q));

        Map<String, AtomicInteger> counts = new HashMap<>();
        Consumer<String> increment = key -> counts.computeIfAbsent(key, ignored -> new AtomicInteger())
                .incrementAndGet();

        courses.forEach(course -> {
            publishAcademyFieldIfIncomplete(dryRun, increment, "courseTitle", "academy_course",
                    course.getId(), "title", course.getTitle(), course.getTitleI18n(), course);
            publishAcademyFieldIfIncomplete(dryRun, increment, "courseSummary", "academy_course",
                    course.getId(), "summary", course.getSummary(), course.getSummaryI18n(), course);
            publishAcademyFieldIfIncomplete(dryRun, increment, "courseDescription", "academy_course",
                    course.getId(), "description", course.getDescription(), course.getDescriptionI18n(), course);
        });

        modules.forEach(module -> {
            AcademyCourse course = courseById.get(module.getCourseId());
            publishAcademyFieldIfIncomplete(dryRun, increment, "moduleTitle", "academy_module",
                    module.getId(), "title", module.getTitle(), module.getTitleI18n(), course);
        });

        lessons.forEach(lesson -> {
            AcademyModule module = moduleById.get(lesson.getModuleId());
            AcademyCourse course = module == null ? null : courseById.get(module.getCourseId());
            publishAcademyFieldIfIncomplete(dryRun, increment, "lessonTitle", "academy_lesson",
                    lesson.getId(), "title", lesson.getTitle(), lesson.getTitleI18n(), course);
            publishAcademyFieldIfIncomplete(dryRun, increment, "lessonContent", "academy_lesson",
                    lesson.getId(), "contentHtml", lesson.getContentHtml(), lesson.getContentHtmlI18n(), course);
            publishAcademyFieldIfIncomplete(dryRun, increment, "lessonPracticeLabel", "academy_lesson",
                    lesson.getId(), "practiceLabel", lesson.getPracticeLabel(), lesson.getPracticeLabelI18n(), course);
        });

        academyQuizQuestionRepository.findAll().forEach(question -> {
            AcademyQuiz quiz = quizById.get(question.getQuizId());
            AcademyCourse course = resolveQuizCourse(quiz, lessonById, moduleById, courseById);
            publishAcademyFieldIfIncomplete(dryRun, increment, "quizQuestion", "academy_quiz_question",
                    question.getId(), "question", question.getQuestion(), question.getQuestionI18n(), course);
            publishAcademyFieldIfIncomplete(dryRun, increment, "quizExplanation", "academy_quiz_question",
                    question.getId(), "explanation", question.getExplanation(), question.getExplanationI18n(), course);

            for (StoredQuizOption option : readQuizOptions(question)) {
                String field = AcademyQuizQuestion.optionFieldKey(option.key());
                Map<String, String> i18n = question.getOptionsI18n() == null
                        ? null : question.getOptionsI18n().get(field);
                publishAcademyFieldIfIncomplete(dryRun, increment, "quizOption", "academy_quiz_question",
                        question.getId(), field, option.text(), i18n, course);
            }
        });

        Map<String, Object> body = new HashMap<>();
        body.put("dryRun", dryRun);
        counts.forEach((key, value) -> body.put(key, value.get()));
        int total = counts.values().stream().mapToInt(AtomicInteger::get).sum();
        body.put("totalEvents", total);
        body.put("message", dryRun
                ? "Dry run — call ?dryRun=false to translate missing Academy languages."
                : "Academy translation events published; updates continue asynchronously.");
        log.info("Academy translation backfill (dryRun={}): totalEvents={}, details={}", dryRun, total, body);
        return ResponseEntity.ok(body);
    }

    private void publishAcademyFieldIfIncomplete(boolean dryRun, Consumer<String> increment,
                                                  String countKey, String entityType, Integer entityId,
                                                  String fieldName, String sourceText,
                                                  Map<String, String> i18n, AcademyCourse course) {
        if (sourceText == null || sourceText.isBlank() || course == null || hasAllAcademyLanguages(i18n)) return;
        increment.accept(countKey);
        if (!dryRun) {
            eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                    entityType, entityId, fieldName, sourceText,
                    course.getSourceLang(), course.getPartnerId()));
        }
    }

    private boolean hasAllAcademyLanguages(Map<String, String> i18n) {
        if (i18n == null) return false;
        return ACADEMY_LANGS.stream().allMatch(lang -> {
            String value = i18n.get(lang);
            return value != null && !value.isBlank();
        });
    }

    private AcademyCourse resolveQuizCourse(AcademyQuiz quiz,
                                             Map<Integer, AcademyLesson> lessonById,
                                             Map<Integer, AcademyModule> moduleById,
                                             Map<Integer, AcademyCourse> courseById) {
        if (quiz == null) return null;
        if (quiz.getCourseId() != null) return courseById.get(quiz.getCourseId());
        AcademyLesson lesson = lessonById.get(quiz.getLessonId());
        AcademyModule module = lesson == null ? null : moduleById.get(lesson.getModuleId());
        return module == null ? null : courseById.get(module.getCourseId());
    }

    private List<StoredQuizOption> readQuizOptions(AcademyQuizQuestion question) {
        if (question.getOptionsJson() == null || question.getOptionsJson().isBlank()) return List.of();
        try {
            return objectMapper.readValue(question.getOptionsJson(), new TypeReference<>() {});
        } catch (Exception exception) {
            log.warn("Skip malformed Academy quiz options for question #{}", question.getId(), exception);
            return List.of();
        }
    }

    private record StoredQuizOption(String key, String text, Boolean correct) {}
}
