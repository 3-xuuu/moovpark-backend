package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyEnrollmentResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLearnerCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyModuleResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.AcademyEnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.AcademyAudienceResolver;
import com.moovpark.moovparkbackend.services.AcademyAudienceResolver.LearnerAudience;
import com.moovpark.moovparkbackend.services.AcademyCertificateService;
import com.moovpark.moovparkbackend.services.AcademyLessonAccessResolver;
import com.moovpark.moovparkbackend.services.AcademyLessonAccessResolver.AccessDecision;
import com.moovpark.moovparkbackend.services.AcademyLearnerService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Phía người học. Đọc nội dung ĐÃ localize theo ngôn ngữ người xem và ghi tiến độ.
 *
 * <p>WHY localize bằng cách clone sang DTO (không mutate entity)?
 * → Entity đang được quản lý trong transaction; gán bản dịch lên nó sẽ khiến
 * dirty-checking ghi đè nội dung nguồn xuống DB. Đúng vết xe đổ của FaqServiceImpl
 * ngày trước. Ở đây mọi thứ đi ra ngoài đều là record mới.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AcademyLearnerServiceImpl implements AcademyLearnerService {

    private final AcademyCourseRepository courseRepository;
    private final AcademyModuleRepository moduleRepository;
    private final AcademyLessonRepository lessonRepository;
    private final AcademyEnrollmentRepository enrollmentRepository;
    private final AcademyLessonProgressRepository progressRepository;
    private final AcademyQuizRepository quizRepository;
    private final AcademyQuizAttemptRepository quizAttemptRepository;
    private final AttachmentRepository attachmentRepository;
    private final PartnerRepository partnerRepository;
    private final AcademyCertificateService certificateService;
    private final AcademyAudienceResolver audienceResolver;
    private final AcademyLessonAccessResolver lessonAccessResolver;

    // ──────────────────────────── đọc ────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<AcademyLearnerCourseResponse> listMyCourses(Integer userId, String lang) {
        // Dò hồ sơ ĐÚNG MỘT LẦN rồi dùng lại cho cả lọc vai trò lẫn khoá nội bộ —
        // hai câu hỏi này cùng suy ra từ một bộ truy vấn.
        LearnerAudience audience = audienceResolver.resolve(userId);

        List<AcademyCourse> courses = new ArrayList<>(courseRepository
                .findByIsPublishedTrueAndPartnerIdIsNullOrderBySortOrderAscIdDesc());

        // Khoá NỘI BỘ do chính tenant của người học tự soạn (Phase 7) — chỉ hiện
        // thêm nếu resolve được root tenant; PARENT hay tài khoản không gắn tenant
        // nào thì bỏ qua nhánh này, không lỗi.
        if (audience.rootTenantId() != null) {
            courses.addAll(courseRepository.findByPartnerIdOrderBySortOrderAscIdDesc(audience.rootTenantId()).stream()
                    .filter(c -> Boolean.TRUE.equals(c.getIsPublished()))
                    .toList());
        }

        if (courses.isEmpty()) return List.of();

        // 1 query lấy hết enrollment của user → tra bằng map, không N+1.
        Map<Integer, AcademyEnrollment> byCourse = enrollmentRepository
                .findByUserIdOrderByUpdatedAtDesc(userId)
                .stream()
                .collect(Collectors.toMap(AcademyEnrollment::getCourseId, e -> e, (a, b) -> a));

        List<AcademyLearnerCourseResponse> out = new ArrayList<>();
        for (AcademyCourse c : courses) {
            AcademyEnrollment enrollment = byCourse.get(c.getId());
            // Khoá sai vai trò VẪN nằm trong danh sách, chỉ mang cờ locked: giấu
            // hẳn thì người học không biết khoá tồn tại để xin quyền, và quản lý
            // không hiểu vì sao nhân viên báo "không thấy khoá anh giao".
            boolean locked = !audienceResolver.canAccess(c, audience);
            out.add(new AcademyLearnerCourseResponse(
                    toCourseResponse(c, lang, null, locked),
                    enrollment == null ? null : toEnrollmentResponse(enrollment, c, audience)));
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public AcademyCourseResponse getCourse(String slug, Integer userId, String lang) {
        // Landing là ĐƯỜNG DUY NHẤT được vào ở trạng thái locked — người học bấm từ
        // card khoá phải đọc được vì sao mình không vào được. Mọi đường khác (bài
        // học, ghi tiến độ, quiz) vẫn 404 như cũ.
        LearnerAudience audience = audienceResolver.resolve(userId);
        AcademyCourse course = requireVisibleCourse(slug, audience);
        if (!audienceResolver.canAccess(course, audience)) {
            // KHÔNG kèm cây chương/bài: người học được biết khoá tồn tại và dành cho
            // vai trò nào, không được biết bên trong dạy gì.
            return toCourseResponse(course, lang, null, true);
        }

        // Tập bài đã hoàn thành — rỗng khi người học chưa ghi danh.
        Set<Integer> completed = enrollmentRepository
                .findByUserIdAndCourseId(userId, course.getId())
                .map(e -> progressRepository.findByEnrollmentId(e.getId()).stream()
                        .filter(p -> p.getCompletedAt() != null)
                        .map(AcademyLessonProgress::getLessonId)
                        .collect(Collectors.toSet()))
                .orElseGet(HashSet::new);

        return toCourseResponse(course, lang, buildTree(course, lang, completed, false, audience), false);
    }

    @Override
    @Transactional
    public AcademyLessonResponse getLesson(String courseSlug, String lessonSlug,
                                           Integer userId, String lang) {
        LearnerAudience audience = audienceResolver.resolve(userId);
        AcademyCourse course = requireAccessible(requireVisibleCourse(courseSlug, audience), audience);
        AcademyLesson lesson = findLessonInCourse(course.getId(), lessonSlug);
        requireLessonAccessible(lesson, audience);

        // Mở bài = ý định học → ghi danh luôn, khỏi bắt bấm thêm nút.
        AcademyEnrollment enrollment = ensureEnrollment(course.getId(), userId);
        enrollment.setLastLessonId(lesson.getId());
        enrollmentRepository.save(enrollment);

        boolean done = progressRepository
                .findByEnrollmentIdAndLessonId(enrollment.getId(), lesson.getId())
                .map(p -> p.getCompletedAt() != null)
                .orElse(false);

        return toLessonResponse(lesson, lang, course.getSourceLang(), true, done,
                lessonAccessResolver.decide(lesson, audience));
    }

    // ──────────────────────────── ghi ────────────────────────────

    @Override
    @Transactional
    public AcademyEnrollmentResponse enroll(Integer courseId, Integer userId) {
        // Trước đây chỉ findById: ghi danh được vào khoá CHƯA publish và vào khoá
        // riêng của tenant khác — thủng đúng lớp cách ly mà getCourse dựng lên.
        AcademyCourse course = requirePublishedCourseById(courseId, userId);
        return toEnrollmentResponse(ensureEnrollment(courseId, userId), course, audienceResolver.resolve(userId));
    }

    @Override
    @Transactional
    public AcademyEnrollmentResponse completeLesson(Integer lessonId, Integer userId) {
        AcademyLesson lesson = requireLesson(lessonId);
        if (lesson.getLessonType() == AcademyLessonType.QUIZ) {
            throw new BusinessException("Quizzes must be taken and submitted; they cannot be marked complete directly.");
        }
        return doCompleteLesson(lesson, userId);
    }

    @Override
    @Transactional
    public AcademyEnrollmentResponse completeQuizLesson(Integer lessonId, Integer userId) {
        return doCompleteLesson(requireLesson(lessonId), userId);
    }

    private AcademyEnrollmentResponse doCompleteLesson(AcademyLesson lesson, Integer userId) {
        // Guard ở CẢ đường ghi, không chỉ đường đọc: thiếu chỗ này thì phụ huynh
        // POST thẳng /lessons/{id}/complete cho khoá nội bộ vẫn tích được tiến độ,
        // đủ 100% là được cấp chứng chỉ khoá mà họ không được phép học.
        LearnerAudience audience = audienceResolver.resolve(userId);
        AcademyCourse course = requireAccessible(courseOfLesson(lesson), audience);
        requireLessonAccessible(lesson, audience);
        AcademyEnrollment enrollment = ensureEnrollment(course.getId(), userId);

        AcademyLessonProgress progress = progressRepository
                .findByEnrollmentIdAndLessonId(enrollment.getId(), lesson.getId())
                .orElseGet(() -> AcademyLessonProgress.builder()
                        .enrollmentId(enrollment.getId())
                        .lessonId(lesson.getId())
                        .build());
        // Idempotent: tick lại bài đã xong không đổi thời điểm hoàn thành ban đầu.
        if (progress.getCompletedAt() == null) progress.setCompletedAt(LocalDateTime.now());
        progressRepository.save(progress);

        enrollment.setLastLessonId(lesson.getId());
        AcademyEnrollment recalculated = recalcProgress(enrollment, course, audience);
        // Cấp chứng chỉ NGAY khi khoá vừa chạm 100% — không bắt người học bấm thêm
        // nút "Nhận chứng chỉ" cho một điều kiện họ đã đủ.
        certificateService.issueIfCompleted(recalculated);
        return toEnrollmentResponse(recalculated, course, audience);
    }

    @Override
    @Transactional
    public AcademyEnrollmentResponse uncompleteLesson(Integer lessonId, Integer userId) {
        AcademyLesson lesson = requireLesson(lessonId);
        LearnerAudience audience = audienceResolver.resolve(userId);
        AcademyCourse course = requireAccessible(courseOfLesson(lesson), audience);
        requireLessonAccessible(lesson, audience);
        AcademyEnrollment enrollment = ensureEnrollment(course.getId(), userId);

        progressRepository.findByEnrollmentIdAndLessonId(enrollment.getId(), lessonId)
                .ifPresent(p -> {
                    p.setCompletedAt(null);
                    progressRepository.save(p);
                });

        AcademyEnrollment recalculated = recalcProgress(enrollment, course, audience);
        // Bỏ tick khiến khoá rớt khỏi 100% → chứng chỉ đã cấp không còn đúng điều
        // kiện, phải thu hồi cùng nhịp — xem AcademyCertificateService#revokeIfIncomplete.
        certificateService.revokeIfIncomplete(recalculated);
        return toEnrollmentResponse(recalculated, course, audience);
    }

    @Override
    @Transactional
    public void trackWatched(Integer lessonId, Integer userId, Integer watchedSec) {
        if (watchedSec == null || watchedSec < 0) return;
        AcademyLesson lesson = requireLesson(lessonId);
        LearnerAudience audience = audienceResolver.resolve(userId);
        AcademyCourse course = requireAccessible(courseOfLesson(lesson), audience);
        requireLessonAccessible(lesson, audience);
        AcademyEnrollment enrollment = ensureEnrollment(course.getId(), userId);

        AcademyLessonProgress progress = progressRepository
                .findByEnrollmentIdAndLessonId(enrollment.getId(), lessonId)
                .orElseGet(() -> AcademyLessonProgress.builder()
                        .enrollmentId(enrollment.getId())
                        .lessonId(lessonId)
                        .build());
        // Chỉ tiến, không lùi: tua ngược video không được xoá tiến độ đã xem.
        progress.setWatchedSec(Math.max(progress.getWatchedSec() == null ? 0 : progress.getWatchedSec(), watchedSec));
        progressRepository.save(progress);
    }

    @Override
    @Transactional(readOnly = true)
    public void assertCourseAccessible(Integer courseId, Integer userId) {
        requirePublishedCourseById(courseId, userId);
    }

    @Override
    @Transactional(readOnly = true)
    public void assertLessonAccessible(Integer lessonId, Integer userId) {
        AcademyLesson lesson = requireLesson(lessonId);
        LearnerAudience audience = audienceResolver.resolve(userId);
        requireAccessible(courseOfLesson(lesson), audience);
        requireLessonAccessible(lesson, audience);
    }

    // ──────────────────────────── helpers ────────────────────────────

    /**
     * WHY nhận thêm {@code userId} kể từ khi có khoá nội bộ tenant (Phase 7)?
     * → Trước đó MỌI khoá publish đều {@code partnerId IS NULL} (ai xem cũng
     * được), nên chỉ cần check publish. Giờ khoá tenant riêng tư theo
     * {@code partnerId} — thiếu check này thì bất kỳ user nào biết slug cũng đọc
     * được tài liệu nội bộ của trung tâm khác.
     */
    private AcademyCourse requirePublishedCourse(String slug, Integer userId) {
        LearnerAudience audience = audienceResolver.resolve(userId);
        return requireAccessible(requireVisibleCourse(slug, audience), audience);
    }

    /**
     * Khoá người học được THẤY: đã publish và (nếu là khoá nội bộ) thuộc đúng
     * tenant của họ. KHÔNG kiểm vai trò.
     *
     * <p>WHY tách khỏi {@link #requirePublishedCourse}? → "Thấy được" và "học được"
     * là hai câu hỏi khác nhau kể từ khi khoá sai vai trò hiện ra ở trạng thái
     * locked. Hai rào ở đây thì KHÔNG bao giờ nới: khoá chưa publish và khoá của
     * tenant khác vẫn phải 404 tuyệt đối — lộ tiêu đề của chúng là rò rỉ thật,
     * khác hẳn việc nói cho nhân viên biết công ty có khoá dành cho vai trò khác.</p>
     */
    private AcademyCourse requireVisibleCourse(String slug, LearnerAudience audience) {
        AcademyCourse course = courseRepository.findBySlug(slug)
                .filter(c -> Boolean.TRUE.equals(c.getIsPublished()))
                .orElseThrow(() -> new ResourceNotFoundException("Course not found '" + slug + "'"));

        if (course.getPartnerId() != null && !course.getPartnerId().equals(audience.rootTenantId())) {
            throw new ResourceNotFoundException("Course not found '" + slug + "'");
        }
        return course;
    }

    /** Bản theo id — dùng cho các đường vào nhận {@code courseId} (enroll, recheck). */
    private AcademyCourse requirePublishedCourseById(Integer courseId, Integer userId) {
        AcademyCourse course = courseRepository.findById(courseId)
                .filter(c -> Boolean.TRUE.equals(c.getIsPublished()))
                .orElseThrow(() -> new ResourceNotFoundException("Course not found #" + courseId));
        return requireAccessible(course, audienceResolver.resolve(userId));
    }

    /**
     * Cổng truy cập MỘT khoá — mọi đường vào (đọc nội dung lẫn ghi tiến độ) đều
     * phải đi qua đây.
     *
     * <p>Hai lớp kiểm:</p>
     * <ol>
     *   <li><b>Cách ly tenant</b> — khoá nội bộ ({@code partnerId != null}) chỉ
     *   thuộc về đúng tenant của người học.</li>
     *   <li><b>Vai trò</b> — uỷ cho {@link AcademyAudienceResolver#canAccess}, nơi
     *   giữ toàn bộ luật: khoá {@code ROLE_LOCKED} chỉ mở cho vai trò được khai,
     *   khoá {@code OPEN} vẫn chặn phụ huynh khỏi tài liệu vận hành nội bộ.</li>
     * </ol>
     *
     * <p>WHY ném 404 chứ không 403: 403 xác nhận "khoá này có tồn tại", biến
     * endpoint thành công cụ dò danh mục nội bộ.</p>
     */
    private AcademyCourse requireAccessible(AcademyCourse course, LearnerAudience audience) {
        if (course.getPartnerId() != null && !course.getPartnerId().equals(audience.rootTenantId())) {
            throw new ResourceNotFoundException("Course not found '" + course.getSlug() + "'");
        }
        if (!audienceResolver.canAccess(course, audience)) {
            throw new ResourceNotFoundException("Course not found '" + course.getSlug() + "'");
        }
        return course;
    }

    private AcademyLesson requireLesson(Integer id) {
        return lessonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found #" + id));
    }

    private void requireLessonAccessible(AcademyLesson lesson, LearnerAudience audience) {
        if (!lessonAccessResolver.canAccess(lesson, audience)) {
            throw new ResourceNotFoundException("Lesson not found #" + lesson.getId());
        }
    }

    private AcademyCourse courseOfLesson(AcademyLesson lesson) {
        AcademyModule module = moduleRepository.findById(lesson.getModuleId())
                .orElseThrow(() -> new ResourceNotFoundException("Lesson #" + lesson.getId() + " has lost its parent module"));
        return courseRepository.findById(module.getCourseId())
                .orElseThrow(() -> new ResourceNotFoundException("Module #" + module.getId() + " has lost its parent course"));
    }

    private AcademyLesson findLessonInCourse(Integer courseId, String lessonSlug) {
        return lessonRepository.findAllByCourseId(courseId).stream()
                .filter(l -> l.getSlug().equals(lessonSlug))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found '" + lessonSlug + "'"));
    }

    /**
     * Ghi danh idempotent.
     *
     * <p>{@code partnerId} chỉ có với chủ trung tâm (Partner gắn thẳng user). Staff
     * hay giáo viên không resolve được → để null; enrollment vẫn hợp lệ, chỉ là
     * không lên được báo cáo theo trung tâm.</p>
     */
    private AcademyEnrollment ensureEnrollment(Integer courseId, Integer userId) {
        return enrollmentRepository.findByUserIdAndCourseId(userId, courseId)
                .orElseGet(() -> {
                    Integer partnerId = partnerRepository.findByUserId(userId)
                            .map(Partner::getId)
                            .orElse(null);
                    return enrollmentRepository.save(AcademyEnrollment.builder()
                            .userId(userId)
                            .partnerId(partnerId)
                            .courseId(courseId)
                            .status(AcademyEnrollmentStatus.IN_PROGRESS)
                            .progressPct(0)
                            .startedAt(LocalDateTime.now())
                            .build());
                });
    }

    /**
     * Tính lại % + đóng khoá khi đủ. Trả về enrollment đã lưu.
     *
     * <p>WHY "đủ" không chỉ là 100% bài học? Nếu khoá có bài thi cuối khoá
     * (xem {@link #finalExamPassed}), phải đạt bài thi đó nữa — thiếu điều kiện
     * này thì final exam chỉ là trang trí, ai không làm vẫn có chứng chỉ.</p>
     */
    private AcademyEnrollment recalcProgress(AcademyEnrollment enrollment, AcademyCourse course,
                                              LearnerAudience audience) {
        Set<Integer> eligibleLessonIds = eligibleLessonIds(course.getId(), audience);
        long total = eligibleLessonIds.size();
        long done = progressRepository.findByEnrollmentId(enrollment.getId()).stream()
                .filter(p -> p.getCompletedAt() != null && eligibleLessonIds.contains(p.getLessonId()))
                .count();

        int pct = total == 0 ? 0 : (int) Math.min(100, Math.round(done * 100.0 / total));
        enrollment.setProgressPct(pct);

        boolean lessonsFinished = total > 0 && done >= total;
        boolean finished = lessonsFinished && finalExamPassed(course.getId(), enrollment.getId());
        enrollment.setStatus(finished ? AcademyEnrollmentStatus.COMPLETED : AcademyEnrollmentStatus.IN_PROGRESS);
        // Bỏ tick một bài sau khi đã xong khoá → mở lại khoá, xoá mốc hoàn thành.
        enrollment.setCompletedAt(finished ? (enrollment.getCompletedAt() != null
                ? enrollment.getCompletedAt() : LocalDateTime.now()) : null);

        return enrollmentRepository.save(enrollment);
    }

    /** true nếu khoá không có bài thi cuối khoá, HOẶC người học đã có 1 lượt đạt. */
    private boolean finalExamPassed(Integer courseId, Integer enrollmentId) {
        return quizRepository.findByCourseId(courseId)
                .map(quiz -> quizAttemptRepository.existsByEnrollmentIdAndQuizIdAndPassedTrue(enrollmentId, quiz.getId()))
                .orElse(true);
    }

    @Override
    @Transactional
    public AcademyEnrollmentResponse recheckCourseCompletion(Integer courseId, Integer userId) {
        AcademyCourse course = requirePublishedCourseById(courseId, userId);
        LearnerAudience audience = audienceResolver.resolve(userId);
        AcademyEnrollment enrollment = ensureEnrollment(courseId, userId);
        AcademyEnrollment recalculated = recalcProgress(enrollment, course, audience);
        certificateService.issueIfCompleted(recalculated);
        return toEnrollmentResponse(recalculated, course, audience);
    }

    private Set<Integer> eligibleLessonIds(Integer courseId, LearnerAudience audience) {
        return lessonRepository.findAllByCourseId(courseId).stream()
                .filter(l -> lessonAccessResolver.canAccess(l, audience))
                .map(AcademyLesson::getId)
                .collect(Collectors.toSet());
    }

    /**
     * Cây chương→bài bằng 2 query.
     *
     * @param includeContent false ở mục lục — không trả body bài để tránh lộ nội
     *                       dung và phình response.
     */
    private List<AcademyModuleResponse> buildTree(AcademyCourse course, String lang,
                                                  Set<Integer> completedLessonIds,
                                                  boolean includeContent,
                                                  LearnerAudience audience) {
        List<AcademyModule> modules = moduleRepository.findByCourseIdOrderBySortOrderAscIdAsc(course.getId());
        if (modules.isEmpty()) return List.of();

        List<Integer> moduleIds = modules.stream().map(AcademyModule::getId).toList();
        Map<Integer, List<AcademyLesson>> byModule = lessonRepository
                .findByModuleIdInOrderBySortOrderAscIdAsc(moduleIds)
                .stream()
                .collect(Collectors.groupingBy(AcademyLesson::getModuleId, HashMap::new, Collectors.toList()));

        // Nạp trước attachment của cả cây trong 1 câu: findById từng bài ở toLessonResponse sau đó
        // trúng cache cấp 1 của transaction thay vì 1 câu mỗi bài (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.7).
        attachmentRepository.findAllById(byModule.values().stream().flatMap(List::stream)
                .map(AcademyLesson::getAttachmentId).filter(java.util.Objects::nonNull).distinct().toList());

        List<AcademyModuleResponse> out = new ArrayList<>();
        for (AcademyModule m : modules) {
            List<AcademyLessonResponse> lessons = byModule.getOrDefault(m.getId(), List.of()).stream()
                    .map(l -> {
                        AccessDecision access = lessonAccessResolver.decide(l, audience);
                        return toLessonResponse(l, lang, course.getSourceLang(), includeContent,
                                completedLessonIds.contains(l.getId()), access);
                    })
                    .toList();
            out.add(new AcademyModuleResponse(
                    m.getId(), m.getCourseId(),
                    LocalizationHelper.pick(m.getTitleI18n(), m.getTitle(), lang, course.getSourceLang()),
                    m.getSortOrder(), lessons));
        }
        return out;
    }

    private AcademyCourseResponse toCourseResponse(AcademyCourse c, String lang,
                                                   List<AcademyModuleResponse> modules,
                                                   boolean locked) {
        String src = c.getSourceLang();
        return new AcademyCourseResponse(
                c.getId(), c.getSlug(),
                LocalizationHelper.pick(c.getTitleI18n(), c.getTitle(), lang, src),
                LocalizationHelper.pick(c.getSummaryI18n(), c.getSummary(), lang, src),
                LocalizationHelper.pick(c.getDescriptionI18n(), c.getDescription(), lang, src),
                c.getCoverImageUrl(), c.getAudienceRoles(), c.getAccessMode(), c.getLevel(), src,
                c.getPartnerId(), c.getIsPublished(), c.getIsMandatory(),
                c.getEstimatedMin(), c.getLessonCount(), c.getCertificateTemplateId(),
                c.getSortOrder(), locked, modules);
    }

    private AcademyLessonResponse toLessonResponse(AcademyLesson l, String lang, String sourceLang,
                                                   boolean includeContent, boolean completed,
                                                   AccessDecision access) {
        boolean locked = !access.allowed();
        String attachmentUrl = null;
        if (!locked && l.getAttachmentId() != null) {
            attachmentUrl = attachmentRepository.findById(l.getAttachmentId())
                    .map(Attachment::getFileUrl)
                    .orElse(null);
        }
        return new AcademyLessonResponse(
                l.getId(), l.getModuleId(), l.getSlug(),
                LocalizationHelper.pick(l.getTitleI18n(), l.getTitle(), lang, sourceLang),
                l.getLessonType(),
                includeContent && !locked
                        ? LocalizationHelper.pick(l.getContentHtmlI18n(), l.getContentHtml(), lang, sourceLang)
                        : null,
                includeContent && !locked ? l.getVideoUrl() : null,
                locked ? null : l.getAttachmentId(),
                includeContent && !locked ? attachmentUrl : null,
                locked ? null : l.getPracticePath(),
                LocalizationHelper.pick(l.getPracticeLabelI18n(), l.getPracticeLabel(), lang, sourceLang),
                l.getAccessPolicy(), l.getRequiredCapabilities(),
                l.getDurationSec(), l.getIsFreePreview(), l.getSortOrder(),
                locked ? null : completed,
                locked, access.reason());
    }

    private AcademyEnrollmentResponse toEnrollmentResponse(AcademyEnrollment e, AcademyCourse course,
                                                            LearnerAudience audience) {
        Set<Integer> eligibleLessonIds = eligibleLessonIds(course.getId(), audience);
        long done = progressRepository.findByEnrollmentId(e.getId()).stream()
                .filter(p -> p.getCompletedAt() != null && eligibleLessonIds.contains(p.getLessonId()))
                .count();
        int visibleProgressPct = eligibleLessonIds.isEmpty() ? 0
                : (int) Math.min(100, Math.round(done * 100.0 / eligibleLessonIds.size()));
        String lastSlug = e.getLastLessonId() == null ? null
                : lessonRepository.findById(e.getLastLessonId())
                .filter(l -> eligibleLessonIds.contains(l.getId()))
                .map(AcademyLesson::getSlug).orElse(null);
        return new AcademyEnrollmentResponse(
                e.getCourseId(), e.getStatus(), visibleProgressPct,
                (int) done, eligibleLessonIds.size(),
                e.getLastLessonId(), lastSlug);
    }
}
