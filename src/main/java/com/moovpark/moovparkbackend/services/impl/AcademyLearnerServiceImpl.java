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
import com.moovpark.moovparkbackend.services.AcademyCertificateService;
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

    /** Vai trò trong {@code audienceRoles} đánh dấu khoá mở cho người ngoài tổ chức. */
    private static final String ROLE_PARENT = "PARENT";

    private final AcademyCourseRepository courseRepository;
    private final AcademyModuleRepository moduleRepository;
    private final AcademyLessonRepository lessonRepository;
    private final AcademyEnrollmentRepository enrollmentRepository;
    private final AcademyLessonProgressRepository progressRepository;
    private final AcademyQuizRepository quizRepository;
    private final AcademyQuizAttemptRepository quizAttemptRepository;
    private final AttachmentRepository attachmentRepository;
    private final ParentRepository parentRepository;
    private final PartnerRepository partnerRepository;
    private final StaffRepository staffRepository;
    private final TeacherRepository teacherRepository;
    private final AcademyCertificateService certificateService;

    // ──────────────────────────── đọc ────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<AcademyLearnerCourseResponse> listMyCourses(Integer userId, String role, String lang) {
        List<AcademyCourse> courses = new ArrayList<>(courseRepository
                .findByIsPublishedTrueAndPartnerIdIsNullOrderBySortOrderAscIdDesc());

        // Khoá NỘI BỘ do chính tenant của người học tự soạn (Phase 7) — chỉ hiện
        // thêm nếu resolve được root tenant; PARENT hay tài khoản không gắn tenant
        // nào thì bỏ qua nhánh này, không lỗi.
        Integer rootTenantId = resolveLearnerRootTenantId(userId);
        if (rootTenantId != null) {
            courses.addAll(courseRepository.findByPartnerIdOrderBySortOrderAscIdDesc(rootTenantId).stream()
                    .filter(c -> Boolean.TRUE.equals(c.getIsPublished()))
                    .toList());
        }

        courses = courses.stream().filter(c -> matchesRole(c, role)).toList();
        if (courses.isEmpty()) return List.of();

        // 1 query lấy hết enrollment của user → tra bằng map, không N+1.
        Map<Integer, AcademyEnrollment> byCourse = enrollmentRepository
                .findByUserIdOrderByUpdatedAtDesc(userId)
                .stream()
                .collect(Collectors.toMap(AcademyEnrollment::getCourseId, e -> e, (a, b) -> a));

        List<AcademyLearnerCourseResponse> out = new ArrayList<>();
        for (AcademyCourse c : courses) {
            AcademyEnrollment enrollment = byCourse.get(c.getId());
            out.add(new AcademyLearnerCourseResponse(
                    toCourseResponse(c, lang, null),
                    enrollment == null ? null : toEnrollmentResponse(enrollment, c)));
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public AcademyCourseResponse getCourse(String slug, Integer userId, String lang) {
        AcademyCourse course = requirePublishedCourse(slug, userId);

        // Tập bài đã hoàn thành — rỗng khi người học chưa ghi danh.
        Set<Integer> completed = enrollmentRepository
                .findByUserIdAndCourseId(userId, course.getId())
                .map(e -> progressRepository.findByEnrollmentId(e.getId()).stream()
                        .filter(p -> p.getCompletedAt() != null)
                        .map(AcademyLessonProgress::getLessonId)
                        .collect(Collectors.toSet()))
                .orElseGet(HashSet::new);

        return toCourseResponse(course, lang, buildTree(course, lang, completed, false));
    }

    @Override
    @Transactional
    public AcademyLessonResponse getLesson(String courseSlug, String lessonSlug,
                                           Integer userId, String lang) {
        AcademyCourse course = requirePublishedCourse(courseSlug, userId);
        AcademyLesson lesson = findLessonInCourse(course.getId(), lessonSlug);

        // Mở bài = ý định học → ghi danh luôn, khỏi bắt bấm thêm nút.
        AcademyEnrollment enrollment = ensureEnrollment(course.getId(), userId);
        enrollment.setLastLessonId(lesson.getId());
        enrollmentRepository.save(enrollment);

        boolean done = progressRepository
                .findByEnrollmentIdAndLessonId(enrollment.getId(), lesson.getId())
                .map(p -> p.getCompletedAt() != null)
                .orElse(false);

        return toLessonResponse(lesson, lang, course.getSourceLang(), true, done);
    }

    // ──────────────────────────── ghi ────────────────────────────

    @Override
    @Transactional
    public AcademyEnrollmentResponse enroll(Integer courseId, Integer userId) {
        // Trước đây chỉ findById: ghi danh được vào khoá CHƯA publish và vào khoá
        // riêng của tenant khác — thủng đúng lớp cách ly mà getCourse dựng lên.
        AcademyCourse course = requirePublishedCourseById(courseId, userId);
        return toEnrollmentResponse(ensureEnrollment(courseId, userId), course);
    }

    @Override
    @Transactional
    public AcademyEnrollmentResponse completeLesson(Integer lessonId, Integer userId) {
        AcademyLesson lesson = requireLesson(lessonId);
        if (lesson.getLessonType() == AcademyLessonType.QUIZ) {
            throw new BusinessException("Bài kiểm tra phải làm và nộp bài, không thể đánh dấu hoàn thành trực tiếp.");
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
        AcademyCourse course = requireAccessible(courseOfLesson(lesson), userId);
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
        AcademyEnrollment recalculated = recalcProgress(enrollment, course);
        // Cấp chứng chỉ NGAY khi khoá vừa chạm 100% — không bắt người học bấm thêm
        // nút "Nhận chứng chỉ" cho một điều kiện họ đã đủ.
        certificateService.issueIfCompleted(recalculated);
        return toEnrollmentResponse(recalculated, course);
    }

    @Override
    @Transactional
    public AcademyEnrollmentResponse uncompleteLesson(Integer lessonId, Integer userId) {
        AcademyLesson lesson = requireLesson(lessonId);
        AcademyCourse course = requireAccessible(courseOfLesson(lesson), userId);
        AcademyEnrollment enrollment = ensureEnrollment(course.getId(), userId);

        progressRepository.findByEnrollmentIdAndLessonId(enrollment.getId(), lessonId)
                .ifPresent(p -> {
                    p.setCompletedAt(null);
                    progressRepository.save(p);
                });

        AcademyEnrollment recalculated = recalcProgress(enrollment, course);
        // Bỏ tick khiến khoá rớt khỏi 100% → chứng chỉ đã cấp không còn đúng điều
        // kiện, phải thu hồi cùng nhịp — xem AcademyCertificateService#revokeIfIncomplete.
        certificateService.revokeIfIncomplete(recalculated);
        return toEnrollmentResponse(recalculated, course);
    }

    @Override
    @Transactional
    public void trackWatched(Integer lessonId, Integer userId, Integer watchedSec) {
        if (watchedSec == null || watchedSec < 0) return;
        AcademyLesson lesson = requireLesson(lessonId);
        AcademyCourse course = requireAccessible(courseOfLesson(lesson), userId);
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

    // ──────────────────────────── helpers ────────────────────────────

    /**
     * WHY nhận thêm {@code userId} kể từ khi có khoá nội bộ tenant (Phase 7)?
     * → Trước đó MỌI khoá publish đều {@code partnerId IS NULL} (ai xem cũng
     * được), nên chỉ cần check publish. Giờ khoá tenant riêng tư theo
     * {@code partnerId} — thiếu check này thì bất kỳ user nào biết slug cũng đọc
     * được tài liệu nội bộ của trung tâm khác.
     */
    private AcademyCourse requirePublishedCourse(String slug, Integer userId) {
        AcademyCourse course = courseRepository.findBySlug(slug)
                .filter(c -> Boolean.TRUE.equals(c.getIsPublished()))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khoá học '" + slug + "'"));
        return requireAccessible(course, userId);
    }

    /** Bản theo id — dùng cho các đường vào nhận {@code courseId} (enroll, recheck). */
    private AcademyCourse requirePublishedCourseById(Integer courseId, Integer userId) {
        AcademyCourse course = courseRepository.findById(courseId)
                .filter(c -> Boolean.TRUE.equals(c.getIsPublished()))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khoá học #" + courseId));
        return requireAccessible(course, userId);
    }

    /**
     * Cổng truy cập MỘT khoá — mọi đường vào (đọc nội dung lẫn ghi tiến độ) đều
     * phải đi qua đây.
     *
     * <p>Hai lớp kiểm:</p>
     * <ol>
     *   <li><b>Cách ly tenant</b> — khoá nội bộ ({@code partnerId != null}) chỉ
     *   thuộc về đúng tenant của người học.</li>
     *   <li><b>Người học NGOÀI tổ chức</b> — phụ huynh là KHÁCH HÀNG, không phải
     *   nhân sự. Khoá không khai {@code PARENT} trong {@code audienceRoles} là
     *   tài liệu vận hành nội bộ (tài chính, nhân sự, giá, phễu tuyển sinh) →
     *   phụ huynh không được đọc. Nhân sự đọc chéo khoá của nhau thì VẪN MỞ, đó
     *   là điều tốt, không chặn.</li>
     * </ol>
     *
     * <p>WHY ném 404 chứ không 403: 403 xác nhận "khoá này có tồn tại", biến
     * endpoint thành công cụ dò danh mục nội bộ.</p>
     */
    private AcademyCourse requireAccessible(AcademyCourse course, Integer userId) {
        if (course.getPartnerId() != null) {
            Integer rootTenantId = resolveLearnerRootTenantId(userId);
            if (!course.getPartnerId().equals(rootTenantId)) {
                throw new ResourceNotFoundException("Không tìm thấy khoá học '" + course.getSlug() + "'");
            }
        }

        // Thứ tự CÓ CHỦ ĐÍCH: matchesRole() thuần bộ nhớ, isExternalLearner() tốn
        // tới 4 truy vấn. Khoá mở cho mọi vai trò (audienceRoles rỗng) hoặc có khai
        // PARENT sẽ thoát ở vế đầu, không tốn query nào.
        if (!matchesRole(course, ROLE_PARENT) && isExternalLearner(userId)) {
            throw new ResourceNotFoundException("Không tìm thấy khoá học '" + course.getSlug() + "'");
        }
        return course;
    }

    /**
     * Người học NGOÀI tổ chức = chỉ có hồ sơ Parent, không có hồ sơ nội bộ nào.
     *
     * <p>WHY không đọc {@code user.getRoles()}? Đó là {@code HashSet} nên
     * {@code findFirst()} trả về vai trò tuỳ ý — dùng cho phân quyền là sai. Hồ sơ
     * (Partner/Staff/Teacher/Parent) là dữ liệu xác định, kiểm được chắc chắn.</p>
     *
     * <p>WHY kiểm hồ sơ nội bộ TRƯỚC: giáo viên có con học tại trung tâm vừa là
     * Teacher vừa là Parent — họ là người trong tổ chức, không được chặn.</p>
     */
    private boolean isExternalLearner(Integer userId) {
        if (partnerRepository.findByUserId(userId).isPresent()) return false;
        if (staffRepository.findByUserId(userId).isPresent()) return false;
        if (teacherRepository.findByUserId(userId).isPresent()) return false;
        return parentRepository.findByUserId(userId).isPresent();
    }

    /**
     * Root tenant của người học — dùng để hiện + xem được khoá nội bộ tenant
     * (Phase 7). Thử lần lượt 3 loại tài khoản hay đăng nhập Academy nhất: chủ
     * trung tâm (Partner), nhân viên (Staff), giáo viên (Teacher). Không khớp
     * loại nào (vd PARENT) → null, người dùng chỉ thấy khoá global.
     */
    private Integer resolveLearnerRootTenantId(Integer userId) {
        var partner = partnerRepository.findByUserId(userId);
        if (partner.isPresent()) return partner.get().resolveTenantRootId();

        var staff = staffRepository.findByUserId(userId);
        if (staff.isPresent() && staff.get().getPartnerId() != null) {
            return partnerRepository.findById(staff.get().getPartnerId())
                    .map(Partner::resolveTenantRootId)
                    .orElse(null);
        }

        var teacher = teacherRepository.findByUserId(userId);
        if (teacher.isPresent()) return teacher.get().getRootTenantId();

        return null;
    }

    private AcademyLesson requireLesson(Integer id) {
        return lessonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài học #" + id));
    }

    private AcademyCourse courseOfLesson(AcademyLesson lesson) {
        AcademyModule module = moduleRepository.findById(lesson.getModuleId())
                .orElseThrow(() -> new ResourceNotFoundException("Bài học #" + lesson.getId() + " mất chương cha"));
        return courseRepository.findById(module.getCourseId())
                .orElseThrow(() -> new ResourceNotFoundException("Chương #" + module.getId() + " mất khoá cha"));
    }

    private AcademyLesson findLessonInCourse(Integer courseId, String lessonSlug) {
        return lessonRepository.findAllByCourseId(courseId).stream()
                .filter(l -> l.getSlug().equals(lessonSlug))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài học '" + lessonSlug + "'"));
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
    private AcademyEnrollment recalcProgress(AcademyEnrollment enrollment, AcademyCourse course) {
        long total = lessonRepository.countByCourseId(course.getId());
        long done = progressRepository.countCompleted(enrollment.getId());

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
        AcademyEnrollment enrollment = ensureEnrollment(courseId, userId);
        AcademyEnrollment recalculated = recalcProgress(enrollment, course);
        certificateService.issueIfCompleted(recalculated);
        return toEnrollmentResponse(recalculated, course);
    }

    /** Khoá không khai vai trò = dành cho tất cả. */
    private boolean matchesRole(AcademyCourse course, String role) {
        String roles = course.getAudienceRoles();
        if (roles == null || roles.isBlank() || role == null || role.isBlank()) return true;
        return List.of(roles.split(",")).stream()
                .map(String::trim)
                .anyMatch(r -> r.equalsIgnoreCase(role));
    }

    /**
     * Cây chương→bài bằng 2 query.
     *
     * @param includeContent false ở mục lục — không trả body bài để tránh lộ nội
     *                       dung và phình response.
     */
    private List<AcademyModuleResponse> buildTree(AcademyCourse course, String lang,
                                                  Set<Integer> completedLessonIds,
                                                  boolean includeContent) {
        List<AcademyModule> modules = moduleRepository.findByCourseIdOrderBySortOrderAscIdAsc(course.getId());
        if (modules.isEmpty()) return List.of();

        List<Integer> moduleIds = modules.stream().map(AcademyModule::getId).toList();
        Map<Integer, List<AcademyLesson>> byModule = lessonRepository
                .findByModuleIdInOrderBySortOrderAscIdAsc(moduleIds)
                .stream()
                .collect(Collectors.groupingBy(AcademyLesson::getModuleId, HashMap::new, Collectors.toList()));

        List<AcademyModuleResponse> out = new ArrayList<>();
        for (AcademyModule m : modules) {
            List<AcademyLessonResponse> lessons = byModule.getOrDefault(m.getId(), List.of()).stream()
                    .map(l -> toLessonResponse(l, lang, course.getSourceLang(), includeContent,
                            completedLessonIds.contains(l.getId())))
                    .toList();
            out.add(new AcademyModuleResponse(
                    m.getId(), m.getCourseId(),
                    LocalizationHelper.pick(m.getTitleI18n(), m.getTitle(), lang, course.getSourceLang()),
                    m.getSortOrder(), lessons));
        }
        return out;
    }

    private AcademyCourseResponse toCourseResponse(AcademyCourse c, String lang,
                                                   List<AcademyModuleResponse> modules) {
        String src = c.getSourceLang();
        return new AcademyCourseResponse(
                c.getId(), c.getSlug(),
                LocalizationHelper.pick(c.getTitleI18n(), c.getTitle(), lang, src),
                LocalizationHelper.pick(c.getSummaryI18n(), c.getSummary(), lang, src),
                LocalizationHelper.pick(c.getDescriptionI18n(), c.getDescription(), lang, src),
                c.getCoverImageUrl(), c.getAudienceRoles(), c.getLevel(), src,
                c.getPartnerId(), c.getIsPublished(), c.getIsMandatory(),
                c.getEstimatedMin(), c.getLessonCount(), c.getCertificateTemplateId(),
                c.getSortOrder(), modules);
    }

    private AcademyLessonResponse toLessonResponse(AcademyLesson l, String lang, String sourceLang,
                                                   boolean includeContent, boolean completed) {
        String attachmentUrl = null;
        if (l.getAttachmentId() != null) {
            attachmentUrl = attachmentRepository.findById(l.getAttachmentId())
                    .map(Attachment::getFileUrl)
                    .orElse(null);
        }
        return new AcademyLessonResponse(
                l.getId(), l.getModuleId(), l.getSlug(),
                LocalizationHelper.pick(l.getTitleI18n(), l.getTitle(), lang, sourceLang),
                l.getLessonType(),
                includeContent
                        ? LocalizationHelper.pick(l.getContentHtmlI18n(), l.getContentHtml(), lang, sourceLang)
                        : null,
                includeContent ? l.getVideoUrl() : null,
                l.getAttachmentId(),
                includeContent ? attachmentUrl : null,
                l.getPracticePath(),
                LocalizationHelper.pick(l.getPracticeLabelI18n(), l.getPracticeLabel(), lang, sourceLang),
                l.getDurationSec(), l.getIsFreePreview(), l.getSortOrder(),
                completed);
    }

    private AcademyEnrollmentResponse toEnrollmentResponse(AcademyEnrollment e, AcademyCourse course) {
        long done = progressRepository.countCompleted(e.getId());
        String lastSlug = e.getLastLessonId() == null ? null
                : lessonRepository.findById(e.getLastLessonId()).map(AcademyLesson::getSlug).orElse(null);
        return new AcademyEnrollmentResponse(
                e.getCourseId(), e.getStatus(), e.getProgressPct(),
                (int) done, course.getLessonCount(),
                e.getLastLessonId(), lastSlug);
    }
}
