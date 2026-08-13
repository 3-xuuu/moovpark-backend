package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.AcademyQuizAttemptRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyQuizRequest;
import com.moovpark.moovparkbackend.dto.response.AcademyQuizAttemptResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyQuizResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.AcademyLearnerService;
import com.moovpark.moovparkbackend.services.AcademyQuizService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Chấm điểm nằm TRỌN ở server.
 *
 * <p>WHY: nếu response gửi kèm cờ {@code correct}, bất kỳ ai mở tab Network cũng
 * đọc được đáp án, và mọi thứ phía sau chỉ còn là trang trí. Vì thế DTO trả cho
 * người học luôn đi qua {@code stripAnswers()}, và điểm số không bao giờ nhận từ
 * client.</p>
 *
 * <p>WHY cùng service phục vụ cả quiz-của-bài-học lẫn bài-thi-cuối-khoá?
 * Chấm điểm/chống-lộ-đáp-án là một khối logic duy nhất, chỉ khác điểm gắn
 * ({@code lessonId} hay {@code courseId}) và hành động SAU khi đạt (tick 1 bài
 * học, hay chấm lại điều kiện hoàn thành cả khoá). Tách 2 service sẽ nhân đôi
 * đúng phần dễ sai nhất.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AcademyQuizServiceImpl implements AcademyQuizService {

    private static final String ET_QUESTION = "academy_quiz_question";

    private final AcademyQuizRepository quizRepository;
    private final AcademyQuizQuestionRepository questionRepository;
    private final AcademyQuizAttemptRepository attemptRepository;
    private final AcademyLessonRepository lessonRepository;
    private final AcademyModuleRepository moduleRepository;
    private final AcademyCourseRepository courseRepository;
    private final AcademyEnrollmentRepository enrollmentRepository;
    private final AcademyLearnerService learnerService;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    /** Hình dạng 1 lựa chọn khi đọc/ghi {@code options_json}. */
    private record StoredOption(String key, String text, Boolean correct) {}

    // ──────────────────────────── soạn thảo — quiz bài học ────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public AcademyQuizResponse getForAuthoring(Integer lessonId, String lang) {
        AcademyQuiz quiz = quizRepository.findByLessonId(lessonId).orElse(null);
        if (quiz == null) return null;
        return toResponse(quiz, lang, sourceLangOfLesson(lessonId), true, LearnerState.AUTHORING);
    }

    @Override
    @Transactional
    public AcademyQuizResponse upsert(Integer lessonId, AcademyQuizRequest request) {
        AcademyLesson lesson = requireLesson(lessonId);
        AcademyQuiz quiz = quizRepository.findByLessonId(lessonId)
                .orElseGet(() -> AcademyQuiz.builder().lessonId(lessonId).build());
        AcademyQuiz saved = saveQuizWithQuestions(quiz, request);

        // Bài có quiz thì loại nội dung phải là QUIZ, kẻo mục lục hiện sai biểu tượng
        // và người học không biết đây là bài kiểm tra.
        if (lesson.getLessonType() != AcademyLessonType.QUIZ) {
            lesson.setLessonType(AcademyLessonType.QUIZ);
            lessonRepository.save(lesson);
        }

        return toResponse(saved, null, null, true, LearnerState.AUTHORING);
    }

    @Override
    @Transactional
    public void delete(Integer lessonId) {
        quizRepository.findByLessonId(lessonId).ifPresent(this::deleteQuizEntity);
    }

    // ──────────────────────────── soạn thảo — bài thi cuối khoá ────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public AcademyQuizResponse getForAuthoringByCourse(Integer courseId, String lang) {
        AcademyQuiz quiz = quizRepository.findByCourseId(courseId).orElse(null);
        if (quiz == null) return null;
        return toResponse(quiz, lang, sourceLangOfCourse(courseId), true, LearnerState.AUTHORING);
    }

    @Override
    @Transactional
    public AcademyQuizResponse upsertForCourse(Integer courseId, AcademyQuizRequest request) {
        requireCourse(courseId);
        AcademyQuiz quiz = quizRepository.findByCourseId(courseId)
                .orElseGet(() -> AcademyQuiz.builder().courseId(courseId).build());
        AcademyQuiz saved = saveQuizWithQuestions(quiz, request);
        return toResponse(saved, null, null, true, LearnerState.AUTHORING);
    }

    @Override
    @Transactional
    public void deleteForCourse(Integer courseId) {
        quizRepository.findByCourseId(courseId).ifPresent(this::deleteQuizEntity);
    }

    // ──────────────────────────── làm bài — quiz bài học ────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public AcademyQuizResponse getForLearner(Integer lessonId, Integer userId, String lang) {
        AcademyQuiz quiz = quizRepository.findByLessonId(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Bài học này chưa có bài kiểm tra"));

        // Câu hỏi quiz LÀ nội dung khoá — phải qua đúng cổng như đọc bài, kẻo đây
        // thành đường vòng đọc được nội dung khoá nội bộ mà không cần ghi danh.
        learnerService.assertCourseAccessible(courseIdOfLesson(lessonId), userId);

        Integer enrollmentId = findEnrollmentId(courseIdOfLesson(lessonId), userId);

        return toResponse(quiz, lang, sourceLangOfLesson(lessonId), false,
                learnerState(enrollmentId, quiz.getId()));
    }

    @Override
    @Transactional
    public AcademyQuizAttemptResponse submit(Integer lessonId, Integer userId,
                                             AcademyQuizAttemptRequest request, String lang) {
        AcademyQuiz quiz = quizRepository.findByLessonId(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Bài học này chưa có bài kiểm tra"));
        learnerService.assertCourseAccessible(courseIdOfLesson(lessonId), userId);
        AcademyEnrollment enrollment = requireEnrollment(courseIdOfLesson(lessonId), userId);

        GradeResult result = grade(quiz, enrollment, request, lang, sourceLangOfLesson(lessonId));

        // Đạt → tick hoàn thành bài, để tiến độ khoá và chứng chỉ chạy đúng luồng
        // chung thay vì có một đường riêng cho bài quiz. completeQuizLesson (không
        // completeLesson) vì bài loại QUIZ giờ bị completeLesson từ chối thẳng —
        // đây là lối đi DUY NHẤT hợp lệ để tick xong một bài kiểm tra.
        if (result.passed) learnerService.completeQuizLesson(lessonId, userId);

        return result.response;
    }

    // ──────────────────────────── làm bài — bài thi cuối khoá ────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public AcademyQuizResponse getFinalExamForLearner(Integer courseId, Integer userId, String lang) {
        AcademyQuiz quiz = quizRepository.findByCourseId(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Khoá này chưa có bài thi cuối khoá"));
        learnerService.assertCourseAccessible(courseId, userId);

        Integer enrollmentId = findEnrollmentId(courseId, userId);

        return toResponse(quiz, lang, sourceLangOfCourse(courseId), false,
                learnerState(enrollmentId, quiz.getId()));
    }

    @Override
    @Transactional
    public AcademyQuizAttemptResponse submitFinalExam(Integer courseId, Integer userId,
                                                       AcademyQuizAttemptRequest request, String lang) {
        AcademyQuiz quiz = quizRepository.findByCourseId(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Khoá này chưa có bài thi cuối khoá"));
        learnerService.assertCourseAccessible(courseId, userId);
        AcademyEnrollment enrollment = requireEnrollment(courseId, userId);

        GradeResult result = grade(quiz, enrollment, request, lang, sourceLangOfCourse(courseId));

        // Bài thi cuối khoá KHÔNG gắn bài học nào để tick — thay vào đó chấm lại
        // điều kiện hoàn thành cả khoá. Nếu mọi bài học đã 100% từ trước, đạt bài
        // thi ở đây là điều kiện cuối cùng còn thiếu → khoá đóng ngay tại lượt nộp.
        if (result.passed) learnerService.recheckCourseCompletion(courseId, userId);

        return result.response;
    }

    // ──────────────────────────── helpers dùng chung ────────────────────────────

    private record GradeResult(AcademyQuizAttemptResponse response, boolean passed) {}

    /** Chấm điểm + ghi lượt làm. Dùng chung cho cả quiz bài học và bài thi cuối khoá. */
    private GradeResult grade(AcademyQuiz quiz, AcademyEnrollment enrollment,
                              AcademyQuizAttemptRequest request, String lang, String srcLang) {
        long used = attemptRepository.countByEnrollmentIdAndQuizId(enrollment.getId(), quiz.getId());
        if (quiz.getMaxAttempts() > 0 && used >= quiz.getMaxAttempts()) {
            throw new BusinessException("Bạn đã dùng hết " + quiz.getMaxAttempts() + " lượt làm bài.");
        }

        List<AcademyQuizQuestion> questions =
                questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId());
        if (questions.isEmpty()) {
            throw new BusinessException("Bài kiểm tra chưa có câu hỏi nào.");
        }

        Map<Integer, List<String>> answers =
                request == null || request.answers() == null ? Map.of() : request.answers();

        List<Integer> wrong = new ArrayList<>();
        List<AcademyQuizAttemptResponse.ReviewItem> review = new ArrayList<>();
        int correctCount = 0;

        for (AcademyQuizQuestion q : questions) {
            List<StoredOption> options = readOptions(q.getOptionsJson());
            Set<String> expected = options.stream()
                    .filter(o -> Boolean.TRUE.equals(o.correct()))
                    .map(StoredOption::key)
                    .collect(Collectors.toCollection(HashSet::new));
            Set<String> given = new HashSet<>(answers.getOrDefault(q.getId(), List.of()));

            // Đúng = trùng KHỚP HOÀN TOÀN. Chọn thừa một đáp án sai vẫn là sai —
            // câu nhiều lựa chọn mà cho điểm từng phần thì tick hết là qua.
            if (expected.equals(given)) correctCount++;
            else wrong.add(q.getId());

            review.add(new AcademyQuizAttemptResponse.ReviewItem(
                    q.getId(),
                    List.copyOf(expected),
                    LocalizationHelper.pick(q.getExplanationI18n(), q.getExplanation(), lang, srcLang)));
        }

        int score = (int) Math.round(correctCount * 100.0 / questions.size());
        boolean passed = score >= quiz.getPassScore();

        attemptRepository.save(AcademyQuizAttempt.builder()
                .enrollmentId(enrollment.getId())
                .quizId(quiz.getId())
                .score(score)
                .passed(passed)
                .answersJson(writeJson(answers))
                .build());

        return new GradeResult(new AcademyQuizAttemptResponse(
                score, passed, quiz.getPassScore(), (int) used + 1, wrong, review), passed);
    }

    /** Ghi đè toàn bộ câu hỏi của 1 quiz (bài học hoặc cuối khoá) trong 1 transaction. */
    private AcademyQuiz saveQuizWithQuestions(AcademyQuiz quiz, AcademyQuizRequest request) {
        quiz.setPassScore(clampScore(request.passScore()));
        quiz.setMaxAttempts(request.maxAttempts() != null && request.maxAttempts() > 0
                ? request.maxAttempts() : 0);
        AcademyQuiz saved = quizRepository.save(quiz);

        // WHY xoá sạch rồi ghi lại thay vì diff từng câu?
        //   Payload không mang id câu hỏi (người soạn kéo-thả, chèn, xoá tự do).
        //   Diff sẽ phải đoán câu nào là câu nào. Lượt làm bài cũ vẫn còn nguyên
        //   trong academy_quiz_attempts — chỉ tham chiếu tới quiz, không tới câu.
        questionRepository.deleteByQuizId(saved.getId());

        List<AcademyQuizRequest.Question> incoming =
                request.questions() == null ? List.of() : request.questions();
        int order = 0;
        for (AcademyQuizRequest.Question q : incoming) {
            if (q.question() == null || q.question().isBlank()) continue;

            List<StoredOption> options = (q.options() == null ? List.<AcademyQuizRequest.Option>of() : q.options())
                    .stream()
                    .filter(o -> o.text() != null && !o.text().isBlank())
                    .map(o -> new StoredOption(o.key(), o.text(), Boolean.TRUE.equals(o.correct())))
                    .toList();
            if (options.isEmpty()) continue;

            AcademyQuizQuestion entity = questionRepository.save(AcademyQuizQuestion.builder()
                    .quizId(saved.getId())
                    .question(q.question())
                    .optionsJson(writeJson(options))
                    .explanation(q.explanation())
                    .sortOrder(order++)
                    .build());

            publishTranslate(entity.getId(), "question", entity.getQuestion());
            publishTranslate(entity.getId(), "explanation", entity.getExplanation());
            // Nội dung lựa chọn cũng phải dịch: người học đổi ngôn ngữ mà thấy câu
            // hỏi đã dịch còn A/B/C/D vẫn tiếng nguồn thì không chọn được đáp án.
            // Mỗi lựa chọn là một sự kiện riêng, khoá theo `key` chứ không theo vị
            // trí — chèn/xoá lựa chọn giữa chừng không làm lệch bản dịch đã có.
            for (StoredOption o : options) {
                publishTranslate(entity.getId(), AcademyQuizQuestion.optionFieldKey(o.key()), o.text());
            }
        }

        return saved;
    }

    private void deleteQuizEntity(AcademyQuiz quiz) {
        questionRepository.deleteByQuizId(quiz.getId());
        quizRepository.delete(quiz);
    }

    private AcademyCourse requireCourse(Integer courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khoá học #" + courseId));
    }

    private AcademyLesson requireLesson(Integer lessonId) {
        return lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài học #" + lessonId));
    }

    private AcademyEnrollment requireEnrollment(Integer courseId, Integer userId) {
        return enrollmentRepository.findByUserIdAndCourseId(userId, courseId)
                .orElseThrow(() -> new BusinessException("Bạn chưa bắt đầu khoá học này."));
    }

    private Integer findEnrollmentId(Integer courseId, Integer userId) {
        return enrollmentRepository.findByUserIdAndCourseId(userId, courseId)
                .map(AcademyEnrollment::getId)
                .orElse(null);
    }

    private Integer courseIdOfLesson(Integer lessonId) {
        AcademyLesson lesson = requireLesson(lessonId);
        return moduleRepository.findById(lesson.getModuleId())
                .map(AcademyModule::getCourseId)
                .orElseThrow(() -> new ResourceNotFoundException("Bài học #" + lessonId + " mất chương cha"));
    }

    private String sourceLangOfLesson(Integer lessonId) {
        return sourceLangOfCourse(courseIdOfLesson(lessonId));
    }

    private String sourceLangOfCourse(Integer courseId) {
        return courseRepository.findById(courseId)
                .map(AcademyCourse::getSourceLang)
                .orElse(LocalizationHelper.DEFAULT_LANG);
    }

    /**
     * @param includeAnswers CHỈ true ở ngữ cảnh soạn thảo. Với người học, cờ
     *                       {@code correct} và phần giải thích bị loại bỏ hoàn toàn
     *                       khỏi response.
     */
    private AcademyQuizResponse toResponse(AcademyQuiz quiz, String lang, String sourceLang,
                                           boolean includeAnswers, LearnerState state) {
        List<AcademyQuizResponse.Question> questions =
                questionRepository.findByQuizIdOrderBySortOrderAscIdAsc(quiz.getId()).stream()
                        .map(q -> {
                            List<StoredOption> stored = readOptions(q.getOptionsJson());
                            long correctCount = stored.stream()
                                    .filter(o -> Boolean.TRUE.equals(o.correct())).count();
                            // Nội dung lựa chọn lấy bản dịch theo ngôn ngữ người xem.
                            // Chưa có bản dịch (câu hỏi tạo trước khi có options_i18n,
                            // hoặc Azure chưa chạy xong) → pick tự trả về text gốc.
                            Map<String, Map<String, String>> optI18n = q.getOptionsI18n();
                            List<AcademyQuizResponse.Option> options = stored.stream()
                                    .map(o -> new AcademyQuizResponse.Option(
                                            o.key(),
                                            LocalizationHelper.pick(
                                                    optI18n == null ? null
                                                            : optI18n.get(AcademyQuizQuestion.optionFieldKey(o.key())),
                                                    o.text(), lang, sourceLang),
                                            includeAnswers ? o.correct() : null))
                                    .toList();
                            return new AcademyQuizResponse.Question(
                                    q.getId(),
                                    LocalizationHelper.pick(q.getQuestionI18n(), q.getQuestion(), lang, sourceLang),
                                    includeAnswers
                                            ? LocalizationHelper.pick(q.getExplanationI18n(), q.getExplanation(), lang, sourceLang)
                                            : null,
                                    correctCount > 1,
                                    options);
                        })
                        .toList();

        return new AcademyQuizResponse(quiz.getId(), quiz.getLessonId(), quiz.getCourseId(), quiz.getPassScore(),
                quiz.getMaxAttempts(), state.attemptsUsed(), state.passed(), state.bestScore(), questions);
    }

    /**
     * Trạng thái làm bài của MỘT học viên với MỘT quiz.
     *
     * <p>Ngữ cảnh soạn thảo không có học viên nào → {@link #AUTHORING}.</p>
     */
    private record LearnerState(int attemptsUsed, boolean passed, Integer bestScore) {
        static final LearnerState AUTHORING = new LearnerState(0, false, null);
    }

    /** Gom 3 truy vấn trạng thái vào một chỗ — mọi đường đọc quiz của học viên dùng chung. */
    private LearnerState learnerState(Integer enrollmentId, Integer quizId) {
        if (enrollmentId == null) return LearnerState.AUTHORING;
        int used = (int) attemptRepository.countByEnrollmentIdAndQuizId(enrollmentId, quizId);
        if (used == 0) return LearnerState.AUTHORING;
        boolean passed = attemptRepository.existsByEnrollmentIdAndQuizIdAndPassedTrue(enrollmentId, quizId);
        Integer best = attemptRepository.findFirstByEnrollmentIdAndQuizIdOrderByScoreDesc(enrollmentId, quizId)
                .map(AcademyQuizAttempt::getScore)
                .orElse(null);
        return new LearnerState(used, passed, best);
    }

    private int clampScore(Integer raw) {
        if (raw == null) return 70;
        return Math.max(1, Math.min(100, raw));
    }

    private List<StoredOption> readOptions(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<StoredOption>>() {});
        } catch (Exception e) {
            // Dữ liệu hỏng ở 1 câu không được làm sập cả bài kiểm tra.
            log.error("Không đọc được options_json: {}", json, e);
            return List.of();
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BusinessException("Không ghi được dữ liệu bài kiểm tra.");
        }
    }

    private void publishTranslate(Integer questionId, String field, String text) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                ET_QUESTION, questionId, field, text, null, null));
    }
}
