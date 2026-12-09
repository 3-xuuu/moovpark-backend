package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademyCourse;
import com.moovpark.moovparkbackend.models.AcademyLesson;
import com.moovpark.moovparkbackend.models.AcademyModule;
import com.moovpark.moovparkbackend.models.AcademyQuiz;
import com.moovpark.moovparkbackend.models.AcademyQuizQuestion;
import com.moovpark.moovparkbackend.models.SubscriptionPlan;
import com.moovpark.moovparkbackend.repositories.AcademyCourseRepository;
import com.moovpark.moovparkbackend.repositories.AcademyLessonRepository;
import com.moovpark.moovparkbackend.repositories.AcademyModuleRepository;
import com.moovpark.moovparkbackend.repositories.AcademyQuizQuestionRepository;
import com.moovpark.moovparkbackend.repositories.AcademyQuizRepository;
import com.moovpark.moovparkbackend.repositories.SubscriptionPlanRepository;
import com.moovpark.moovparkbackend.services.SystemTranslationCatalog;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Liệt kê field dịch được của Academy và gói dịch vụ. Logic duyệt cây Academy chuyển từ endpoint backfill cũ
 * ({@code POST /api/translate/backfill-academy}) vì job dịch theo yêu cầu thay thế nó.
 *
 * <p>Academy là nội dung hệ thống dùng chung cho Academy UI nên phải dịch đủ mọi ngôn ngữ giao diện, không theo cấu hình
 * ngôn ngữ của một tenant. Quiz không có khoá {@code course_id} trực tiếp thì lần ngược qua bài học → chương → khoá.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DatabaseSystemTranslationCatalog implements SystemTranslationCatalog {

    /** Gói dịch vụ không có ngôn ngữ nguồn riêng; nội dung gốc luôn viết bằng tiếng Việt (như trước đây). */
    private static final String PLAN_SOURCE_LANG = "vi";

    private final AcademyCourseRepository academyCourseRepository;
    private final AcademyModuleRepository academyModuleRepository;
    private final AcademyLessonRepository academyLessonRepository;
    private final AcademyQuizRepository academyQuizRepository;
    private final AcademyQuizQuestionRepository academyQuizQuestionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<TranslatableContentSavedEvent> scan() {
        List<TranslatableContentSavedEvent> out = new ArrayList<>();

        List<AcademyCourse> courses = academyCourseRepository.findAll();
        Map<Integer, AcademyCourse> courseById = index(courses, AcademyCourse::getId);
        List<AcademyModule> modules = academyModuleRepository.findAll();
        Map<Integer, AcademyModule> moduleById = index(modules, AcademyModule::getId);
        List<AcademyLesson> lessons = academyLessonRepository.findAll();
        Map<Integer, AcademyLesson> lessonById = index(lessons, AcademyLesson::getId);
        Map<Integer, AcademyQuiz> quizById = index(academyQuizRepository.findAll(), AcademyQuiz::getId);

        courses.forEach(course -> {
            add(out, "academy_course", course.getId(), "title", course.getTitle(), course);
            add(out, "academy_course", course.getId(), "summary", course.getSummary(), course);
            add(out, "academy_course", course.getId(), "description", course.getDescription(), course);
        });
        modules.forEach(module ->
                add(out, "academy_module", module.getId(), "title", module.getTitle(), courseById.get(module.getCourseId())));
        lessons.forEach(lesson -> {
            AcademyModule module = moduleById.get(lesson.getModuleId());
            AcademyCourse course = module == null ? null : courseById.get(module.getCourseId());
            add(out, "academy_lesson", lesson.getId(), "title", lesson.getTitle(), course);
            add(out, "academy_lesson", lesson.getId(), "contentHtml", lesson.getContentHtml(), course);
            add(out, "academy_lesson", lesson.getId(), "practiceLabel", lesson.getPracticeLabel(), course);
        });
        academyQuizQuestionRepository.findAll().forEach(question -> {
            AcademyCourse course = quizCourse(quizById.get(question.getQuizId()), lessonById, moduleById, courseById);
            add(out, "academy_quiz_question", question.getId(), "question", question.getQuestion(), course);
            add(out, "academy_quiz_question", question.getId(), "explanation", question.getExplanation(), course);
            for (StoredQuizOption option : readQuizOptions(question)) {
                add(out, "academy_quiz_question", question.getId(), AcademyQuizQuestion.optionFieldKey(option.key()), option.text(), course);
            }
        });

        for (SubscriptionPlan plan : subscriptionPlanRepository.findAll()) {
            // features là List<String>; pipeline dịch coi cả danh sách là một chữ nối bằng "\n" (khớp chỗ phát sự kiện ở AdminPricingController).
            if (plan.getFeatures() == null || plan.getFeatures().isEmpty()) continue;
            out.add(new TranslatableContentSavedEvent("subscription_plan", plan.getId(), "features",
                    String.join("\n", plan.getFeatures()), PLAN_SOURCE_LANG, null));
        }
        return out;
    }

    /** Bỏ field rỗng và field không thuộc khoá nào (mồ côi, không biết ngôn ngữ nguồn). */
    private static void add(List<TranslatableContentSavedEvent> out, String type, Integer id, String field,
                            String text, AcademyCourse course) {
        if (text == null || text.isBlank() || course == null) return;
        out.add(new TranslatableContentSavedEvent(type, id, field, text, course.getSourceLang(), course.getPartnerId()));
    }

    private static <T> Map<Integer, T> index(List<T> rows, Function<T, Integer> id) {
        return rows.stream().collect(Collectors.toMap(id, Function.identity()));
    }

    private static AcademyCourse quizCourse(AcademyQuiz quiz, Map<Integer, AcademyLesson> lessonById,
                                            Map<Integer, AcademyModule> moduleById, Map<Integer, AcademyCourse> courseById) {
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
