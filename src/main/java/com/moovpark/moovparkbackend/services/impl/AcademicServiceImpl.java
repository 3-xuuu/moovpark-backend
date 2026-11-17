package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.AcademicRequests.*;
import com.moovpark.moovparkbackend.dto.response.AcademicResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.LessonRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.AcademicService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AcademicServiceImpl implements AcademicService {

    private final AcademicProgramRepository programRepository;
    private final CourseRepository courseRepository;
    private final LessonRepository lessonRepository;
    private final AttachmentRepository attachmentRepository;
    private final FileService fileService;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final RevalidationService revalidationService;
    private final PlanQuotaValidator quotaValidator;

    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }

    private void publishTranslate(String entityType, Integer id, String field, String text, String sourceLang, Integer partnerId) {
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                entityType, id, field, text, sourceLang, partnerId));
    }

    // ==================== PROGRAMS ====================

    @Override
    @Transactional(readOnly = true)
    public List<ProgramSummary> getPrograms(Integer partnerId) {
        return toProgramSummaries(programRepository.findByPartnerId(partnerId));
    }

    @Override
    @Transactional(readOnly = true)
    public ProgramDetail getProgram(Integer id, Integer partnerId) {
        AcademicProgram program = findProgramOrThrow(id, partnerId);
        List<CourseSummary> courses = courseRepository.findByProgramIdAndPartnerId(id, partnerId).stream()
                .map(this::toCourseSummary)
                .toList();
        return new ProgramDetail(
                program.getId(), program.getName(), program.getDescription(), program.getImageUrl(),
                courses, program.isVisible(), program.getCreatedAt(), program.getUpdatedAt()
        );
    }

    // ── Teacher-scoped reads: membership thuần {root ∪ zone-assigned} (xem AcademicScopeResolver) ──

    @Override
    @Transactional(readOnly = true)
    public List<ProgramSummary> getProgramsInScope(List<Integer> partnerIds) {
        if (partnerIds == null || partnerIds.isEmpty()) return List.of();
        return toProgramSummaries(programRepository.findByPartnerIdIn(partnerIds));
    }

    @Override
    @Transactional(readOnly = true)
    public ProgramDetail getProgramInScope(Integer id, List<Integer> partnerIds) {
        List<Integer> scope = partnerIds == null ? List.of() : partnerIds;
        AcademicProgram program = programRepository.findByIdAndPartnerIdIn(id, scope)
                .orElseThrow(() -> new ResourceNotFoundException("Program not found for ID: " + id));
        List<CourseSummary> courses = courseRepository.findByProgramIdAndPartnerIdIn(id, scope).stream()
                .map(this::toCourseSummary)
                .toList();
        return new ProgramDetail(
                program.getId(), program.getName(), program.getDescription(), program.getImageUrl(),
                courses, program.isVisible(), program.getCreatedAt(), program.getUpdatedAt()
        );
    }

    @Override
    @Transactional
    public ProgramSummary createProgram(CreateProgramRequest request, MultipartFile image, Integer partnerId) {
        // Quota gate (plan_limits): chan khi cham tran so CHUONG TRINH cua goi.
        quotaValidator.assertCanAdd(QuotaResource.PROGRAM, partnerId);
        AcademicProgram program = AcademicProgram.builder()
                .partnerId(partnerId)
                .name(request.name())
                .description(request.description())
                .build();
        
        if (image != null && !image.isEmpty()) {
            program.setImageUrl(fileService.saveFile(image, "programs"));
        } else if (request.imageUrl() != null) {
            program.setImageUrl(request.imageUrl());
        }

        AcademicProgram saved = programRepository.save(program);
        // Tao moi → fanout dich name + description neu co.
        String srcLang = resolveSourceLang(partnerId);
        publishTranslate("academic_program", saved.getId(), "name", saved.getName(), srcLang, partnerId);
        publishTranslate("academic_program", saved.getId(), "description", saved.getDescription(), srcLang, partnerId);
        // Program hien tren landing (signaturePrograms + getPublicCourses) → invalidate cache.
        revalidationService.invalidateByPartnerId(partnerId);
        return toProgramSummary(saved);
    }

    @Override
    @Transactional
    public ProgramSummary updateProgram(Integer id, UpdateProgramRequest request, MultipartFile image, Integer partnerId) {
        AcademicProgram program = findProgramOrThrow(id, partnerId);

        // Track changed → publish chi khi value thuc su doi.
        boolean nameChanged = request.name() != null
                && !request.name().equals(program.getName())
                && !request.name().isBlank();
        boolean descChanged = request.description() != null
                && !request.description().equals(program.getDescription())
                && !request.description().isBlank();

        program.setName(request.name());
        program.setDescription(request.description());

        if (image != null && !image.isEmpty()) {
            if (program.getImageUrl() != null) {
                fileService.deleteFile(program.getImageUrl());
            }
            program.setImageUrl(fileService.saveFile(image, "programs"));
        } else if (request.imageUrl() != null) {
            program.setImageUrl(request.imageUrl());
        }

        AcademicProgram saved = programRepository.save(program);
        String srcLang = resolveSourceLang(partnerId);
        if (nameChanged) publishTranslate("academic_program", saved.getId(), "name", saved.getName(), srcLang, partnerId);
        if (descChanged) publishTranslate("academic_program", saved.getId(), "description", saved.getDescription(), srcLang, partnerId);
        revalidationService.invalidateByPartnerId(partnerId);
        return toProgramSummary(saved);
    }

    @Override
    @Transactional
    public void deleteProgram(Integer id, Integer partnerId) {
        AcademicProgram program = findProgramOrThrow(id, partnerId);
        // Còn khóa học thì FK chặn xóa và client nhận 500: báo 400 để người dùng xóa/chuyển khóa trước.
        if (!courseRepository.findByProgramId(id).isEmpty()) {
            throw new BusinessException("PROGRAM_HAS_COURSES",
                    "This program still has courses. Delete or move its courses before deleting the program.");
        }
        if (program.getImageUrl() != null) {
            fileService.deleteFile(program.getImageUrl());
        }
        programRepository.delete(program);
        revalidationService.invalidateByPartnerId(partnerId);
    }

    @Override
    @Transactional
    public ProgramSummary cloneProgram(Integer id, CloneProgramRequest request, Integer partnerId) {
        AcademicProgram source = findProgramOrThrow(id, partnerId);
        String newName = request.name().trim();
        guardDuplicateProgramName(newName, partnerId);

        // Bản sao là 1 chương trình MỚI → ăn quota như tạo tay. Chặn trước khi ghi bất cứ thứ gì.
        quotaValidator.assertCanAdd(QuotaResource.PROGRAM, partnerId);

        // Chương trình sao chép thuộc về partner ĐANG THAO TÁC, không phải partner của bản
        // gốc: root xem được chương trình của zone con (query có nhánh cascade), nhân bản
        // phải rơi vào đúng nơi người dùng đang đứng.
        AcademicProgram cloned = programRepository.save(AcademicProgram.builder()
                .partnerId(partnerId)
                .name(newName)
                .description(source.getDescription())
                // imageUrl chỉ là URL hiển thị (không phải file riêng của entity) → chia sẻ an toàn.
                .imageUrl(source.getImageUrl())
                .build());

        int courseCount = 0;
        for (Course sourceCourse : courseRepository.findByProgramId(source.getId())) {
            cloneCourseInto(sourceCourse, cloned.getId(), sourceCourse.getTitle(), partnerId);
            courseCount++;
        }

        String srcLang = resolveSourceLang(partnerId);
        publishTranslate("academic_program", cloned.getId(), "name", cloned.getName(), srcLang, partnerId);
        publishTranslate("academic_program", cloned.getId(), "description", cloned.getDescription(), srcLang, partnerId);
        revalidationService.invalidateByPartnerId(partnerId);

        log.info("Cloned program {} -> {} ({} courses) for partner {}", id, cloned.getId(), courseCount, partnerId);
        return toProgramSummary(cloned);
    }

    // ==================== COURSES ====================

    @Override
    @Transactional(readOnly = true)
    public List<CourseSummary> getCourses(Integer programId, Integer partnerId) {
        return courseRepository.findByProgramIdAndPartnerId(programId, partnerId).stream()
                .map(this::toCourseSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CourseSummary> getAllCourses(Integer partnerId) {
        return courseRepository.findByPartnerId(partnerId).stream()
                .map(this::toCourseSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CourseSummary> getAllCoursesInScope(List<Integer> partnerIds) {
        if (partnerIds == null || partnerIds.isEmpty()) return List.of();
        return courseRepository.findByPartnerIdIn(partnerIds).stream()
                .map(this::toCourseSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CourseDetail getCourse(Integer id, Integer partnerId) {
        Course course = findCourseOrThrow(id, partnerId);
        List<LessonSummary> lessons = lessonRepository.findByCourseId(id).stream()
                .map(this::toLessonSummary)
                .toList();
        return new CourseDetail(
                course.getId(), course.getPartnerId(), course.getTitle(), course.getLevel(), course.getFileUrl(),
                course.getTotalLessons(), course.getProgramId(), course.getActivities(),
                lessons, course.isVisible(), toCourseInsightsMetadata(course), course.getCreatedAt(), course.getUpdatedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<CourseSummary> getCoursesInScope(Integer programId, List<Integer> partnerIds) {
        if (partnerIds == null || partnerIds.isEmpty()) return List.of();
        return courseRepository.findByProgramIdAndPartnerIdIn(programId, partnerIds).stream()
                .map(this::toCourseSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CourseDetail getCourseInScope(Integer id, List<Integer> partnerIds) {
        List<Integer> scope = partnerIds == null ? List.of() : partnerIds;
        Course course = courseRepository.findByIdAndPartnerIdIn(id, scope)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found for ID: " + id));
        List<LessonSummary> lessons = lessonRepository.findByCourseId(id).stream()
                .map(this::toLessonSummary)
                .toList();
        return new CourseDetail(
                course.getId(), course.getPartnerId(), course.getTitle(), course.getLevel(), course.getFileUrl(),
                course.getTotalLessons(), course.getProgramId(), course.getActivities(),
                lessons, course.isVisible(), toCourseInsightsMetadata(course), course.getCreatedAt(), course.getUpdatedAt()
        );
    }

    @Override
    @Transactional
    public CourseSummary createCourse(CreateCourseRequest request, MultipartFile file, Integer partnerId) {
        assertCourseTitleFree(request.programId(), request.title(), null);
        // WHY khong con quota gate o day: goi gioi han o cap PROGRAM (createProgram),
        //   khong gioi han so Course le. Xem QuotaResource.PROGRAM.
        Course course = Course.builder()
                .partnerId(partnerId)
                .programId(request.programId())
                .title(request.title())
                .level(request.level())
                .totalLessons(request.totalLessons())
                .activities(buildActivities(request.title(), request.activityColumns(), request.activityRows()))
                .build();

        if (file != null && !file.isEmpty()) {
            course.setFileUrl(fileService.saveFile(file, "course/documents"));
        }

        Course saved = courseRepository.save(course);
        publishTranslate("course", saved.getId(), "title", saved.getTitle(), resolveSourceLang(partnerId), partnerId);
        publishTranslate("course", saved.getId(), "level", saved.getLevel(), resolveSourceLang(partnerId), partnerId);
        revalidationService.invalidateByPartnerId(partnerId);
        return toCourseSummary(saved);
    }

    @Override
    @Transactional
    public CourseSummary updateCourse(Integer id, UpdateCourseRequest request, MultipartFile file, Integer partnerId) {
        Course course = findCourseOrThrow(id, partnerId);

        boolean titleChanged = request.title() != null
                && !request.title().equals(course.getTitle());
        if (titleChanged) assertCourseTitleFree(course.getProgramId(), request.title(), course.getId());
        boolean levelChanged = request.level() != null && !request.level().equals(course.getLevel());

        course.setTitle(request.title());
        course.setLevel(request.level());
        course.setTotalLessons(request.totalLessons());
        course.setActivities(buildActivities(request.title(), request.activityColumns(), request.activityRows()));

        if (file != null && !file.isEmpty()) {
            fileService.deleteFile(course.getFileUrl());
            course.setFileUrl(fileService.saveFile(file, "course/documents"));
        }

        Course saved = courseRepository.save(course);
        if (titleChanged) publishTranslate("course", saved.getId(), "title", saved.getTitle(), resolveSourceLang(partnerId), partnerId);
        if (levelChanged) publishTranslate("course", saved.getId(), "level", saved.getLevel(), resolveSourceLang(partnerId), partnerId);
        revalidationService.invalidateByPartnerId(partnerId);
        return toCourseSummary(saved);
    }

    @Override
    @Transactional
    public void deleteCourse(Integer id, Integer partnerId) {
        Course course = findCourseOrThrow(id, partnerId);
        // Khoá còn lớp đang mở thì lớp sẽ mất khoá học đang dạy: chặn, phải đóng/chuyển lớp trước.
        if (courseRepository.hasOpenClasses(id)) {
            throw new BusinessException("COURSE_HAS_ACTIVE_CLASSES",
                    "This course still has open classes. Close or move those classes before deleting it.");
        }
        fileService.deleteFile(course.getFileUrl());
        courseRepository.delete(course);
        revalidationService.invalidateByPartnerId(partnerId);
    }

    /**
     * Trùng tên khoá TRONG CÙNG chương trình (không phân biệt hoa thường) bị chặn — cùng quy tắc với cloneCourse, vì sheet
     * Bài học của file import chỉ tham chiếu khoá theo tên. {@code excludeId} = khoá đang sửa (không tự trùng với chính nó).
     */
    private void assertCourseTitleFree(Integer programId, String title, Integer excludeId) {
        if (programId == null || title == null || title.isBlank()) return;
        String wanted = title.trim();
        boolean taken = courseRepository.findByProgramId(programId).stream()
                .filter(c -> !c.getId().equals(excludeId))
                .anyMatch(c -> c.getTitle() != null && c.getTitle().trim().equalsIgnoreCase(wanted));
        if (taken) {
            throw new BusinessException("COURSE_TITLE_TAKEN",
                    "This program already has a course named '%s'. Please choose another name.".formatted(wanted));
        }
    }

    @Override
    @Transactional
    public CourseSummary cloneCourse(Integer id, CloneCourseRequest request, Integer partnerId) {
        Course source = findCourseOrThrow(id, partnerId);
        String newTitle = request.title().trim();

        // null = nhân bản tại chỗ. Khác null thì phải verify chương trình đích thuộc scope
        // của caller, nếu không sẽ là đường ghi chéo sang tenant khác.
        Integer targetProgramId = request.targetProgramId() != null
                ? findProgramOrThrow(request.targetProgramId(), partnerId).getId()
                : source.getProgramId();

        // Trùng tên khóa TRONG CÙNG chương trình gây đúng vấn đề như trùng tên chương
        // trình: sheet Bài học của file import chỉ tham chiếu theo tên khóa.
        boolean titleTaken = courseRepository.findByProgramId(targetProgramId).stream()
                .anyMatch(c -> c.getTitle() != null && c.getTitle().trim().equalsIgnoreCase(newTitle));
        if (titleTaken) {
            throw new BusinessException("The target program already has a course named '%s'. Please choose another name.".formatted(newTitle));
        }

        // WHY không quota gate: gói giới hạn ở cấp PROGRAM, Course là unlimited
        // (xem createCourse + QuotaResource.PROGRAM).
        Course cloned = cloneCourseInto(source, targetProgramId, newTitle, partnerId);
        revalidationService.invalidateByPartnerId(partnerId);

        log.info("Cloned course {} -> {} (program {}) for partner {}", id, cloned.getId(), targetProgramId, partnerId);
        return toCourseSummary(cloned);
    }

    // ==================== LESSONS ====================

    @Override
    @Transactional(readOnly = true)
    public List<LessonSummary> getLessons(Integer courseId) {
        return lessonRepository.findByCourseId(courseId).stream()
                .map(this::toLessonSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public LessonDetail getLesson(Integer id) {
        Lesson lesson = findLessonOrThrow(id);
        List<AttachmentResponse> attachments = attachmentRepository
                .findByAttachableTypeAndAttachableId(AttachableType.LESSON, id).stream()
                .map(this::toAttachmentResponse)
                .toList();
        return new LessonDetail(
                lesson.getId(), lesson.getTitle(), lesson.getContent(), lesson.getDescription(),
                lesson.getCourseId(), attachments, lesson.isVisible(), lesson.getCreatedAt(), lesson.getUpdatedAt()
        );
    }

    @Override
    @Transactional
    public LessonSummary createLesson(Integer courseId, CreateLessonRequest request) {
        Lesson lesson = Lesson.builder()
                .courseId(courseId)
                .title(request.title())
                .content(request.content())
                .description(request.description())
                .build();
        Lesson saved = lessonRepository.save(lesson);

        // Fire auto-dịch cho 3 field. partnerId resolve qua course (Lesson không giữ trực tiếp).
        Integer partnerId = resolveCoursePartnerId(courseId);
        String srcLang = resolveSourceLang(partnerId);
        publishTranslate("lesson", saved.getId(), "title", saved.getTitle(), srcLang, partnerId);
        publishTranslate("lesson", saved.getId(), "content", saved.getContent(), srcLang, partnerId);
        publishTranslate("lesson", saved.getId(), "description", saved.getDescription(), srcLang, partnerId);
        return toLessonSummary(saved);
    }

    @Override
    @Transactional
    public LessonSummary updateLesson(Integer id, UpdateLessonRequest request) {
        Lesson lesson = findLessonOrThrow(id);

        // Chỉ dịch lại field thực sự đổi (tiết kiệm Azure quota + tránh reset review thừa).
        boolean titleChanged = request.title() != null && !request.title().equals(lesson.getTitle());
        boolean contentChanged = request.content() != null && !request.content().equals(lesson.getContent());
        boolean descChanged = request.description() != null && !request.description().equals(lesson.getDescription());

        lesson.setTitle(request.title());
        lesson.setContent(request.content());
        lesson.setDescription(request.description());
        Lesson saved = lessonRepository.save(lesson);

        Integer partnerId = resolveCoursePartnerId(saved.getCourseId());
        String srcLang = resolveSourceLang(partnerId);
        if (titleChanged) publishTranslate("lesson", saved.getId(), "title", saved.getTitle(), srcLang, partnerId);
        if (contentChanged) publishTranslate("lesson", saved.getId(), "content", saved.getContent(), srcLang, partnerId);
        if (descChanged) publishTranslate("lesson", saved.getId(), "description", saved.getDescription(), srcLang, partnerId);
        return toLessonSummary(saved);
    }

    /** partnerId sở hữu course — cần cho fallback sourceLang + denorm TranslationReview. */
    private Integer resolveCoursePartnerId(Integer courseId) {
        return courseRepository.findById(courseId).map(Course::getPartnerId).orElse(null);
    }

    @Override
    @Transactional
    public void deleteLesson(Integer id) {
        Lesson lesson = findLessonOrThrow(id);
        // WHY: Xóa tất cả polymorphic attachments trước khi xóa lesson, tránh orphan files
        List<Attachment> attachments = attachmentRepository
                .findByAttachableTypeAndAttachableId(AttachableType.LESSON, id);
        attachments.forEach(a -> fileService.deleteFile(a.getFileUrl()));
        attachmentRepository.deleteByAttachableTypeAndAttachableId(AttachableType.LESSON, id);
        lessonRepository.delete(lesson);
    }

    // ==================== LESSON ATTACHMENTS ====================

    @Override
    @Transactional(readOnly = true)
    public List<AttachmentResponse> getLessonAttachments(Integer lessonId) {
        return attachmentRepository
                .findByAttachableTypeAndAttachableId(AttachableType.LESSON, lessonId).stream()
                .map(this::toAttachmentResponse)
                .toList();
    }

    @Override
    @Transactional
    public AttachmentResponse addLessonAttachment(Integer lessonId, MultipartFile file, String description) {
        Lesson lesson = findLessonOrThrow(lessonId);
        Integer partnerId = resolveCoursePartnerId(lesson.getCourseId());
        quotaValidator.assertCanStoreBytes(partnerId, file.getSize(), 0L);

        String fileUrl = fileService.saveFile(file, "lesson/attachments");
        Attachment attachment = Attachment.builder()
                .attachableType(AttachableType.LESSON)
                .attachableId(lessonId)
                .fileUrl(fileUrl)
                .fileType(file.getContentType())
                .description(description)
                .fileSize(file.getSize())
                .build();
        return toAttachmentResponse(attachmentRepository.save(attachment));
    }

    @Override
    @Transactional
    public void deleteLessonAttachment(Integer attachmentId) {
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found"));
        fileService.deleteFile(attachment.getFileUrl());
        attachmentRepository.delete(attachment);
    }

    // ==================== PRIVATE HELPERS ====================

    /**
     * Chặn trùng tên chương trình trong scope partner.
     *
     * WHY chặn: tên chương trình là KHÓA nối sheet khi import Excel
     * ({@code AcademicImportService}). Hai chương trình trùng tên khiến file import không
     * xác định được khóa học thuộc chương trình nào — lỗi phát sinh ở tận màn hình khác,
     * rất khó truy. Chặn ngay lúc tạo bản sao rẻ hơn nhiều.
     */
    private void guardDuplicateProgramName(String name, Integer partnerId) {
        String key = name.trim().toLowerCase();
        boolean taken = programRepository.findByPartnerId(partnerId).stream()
                .anyMatch(p -> p.getName() != null && p.getName().trim().toLowerCase().equals(key));
        if (taken) {
            throw new BusinessException("A program named '%s' already exists. Please choose another name.".formatted(name));
        }
    }

    /**
     * Sao chép 1 khóa học (kèm mọi bài học) sang chương trình đích. Dùng chung bởi
     * {@link #cloneProgram} (sao cả cây) và {@link #cloneCourse} (sao 1 khóa).
     *
     * <p>KHÔNG sao {@code fileUrl}: hai khóa trỏ chung 1 file trên đĩa thì xoá khóa này
     * sẽ làm hỏng file của khóa kia ({@code deleteCourse} có gọi {@code fileService.deleteFile}).
     * Bài học cũng không sao attachment vì lý do y hệt.</p>
     */
    private Course cloneCourseInto(Course source, Integer targetProgramId, String newTitle, Integer partnerId) {
        Course cloned = courseRepository.save(Course.builder()
                .partnerId(partnerId)
                .programId(targetProgramId)
                .title(newTitle)
                .level(source.getLevel())
                .totalLessons(source.getTotalLessons())
                .minAge(source.getMinAge())
                .maxAge(source.getMaxAge())
                .levelOrder(source.getLevelOrder())
                .prerequisiteCourseIds(new ArrayList<>(source.getPrerequisiteCourseIds()))
                .nextCourseIds(new ArrayList<>(source.getNextCourseIds()))
                .targetSkills(new ArrayList<>(source.getTargetSkills()))
                .activities(source.getActivities())
                .build());

        String srcLang = resolveSourceLang(partnerId);
        publishTranslate("course", cloned.getId(), "title", cloned.getTitle(), srcLang, partnerId);
        publishTranslate("course", cloned.getId(), "level", cloned.getLevel(), srcLang, partnerId);

        for (Lesson sourceLesson : lessonRepository.findByCourseId(source.getId())) {
            Lesson clonedLesson = lessonRepository.save(Lesson.builder()
                    .courseId(cloned.getId())
                    .title(sourceLesson.getTitle())
                    .content(sourceLesson.getContent())
                    .description(sourceLesson.getDescription())
                    .build());
            publishTranslate("lesson", clonedLesson.getId(), "title", clonedLesson.getTitle(), srcLang, partnerId);
            publishTranslate("lesson", clonedLesson.getId(), "content", clonedLesson.getContent(), srcLang, partnerId);
            publishTranslate("lesson", clonedLesson.getId(), "description", clonedLesson.getDescription(), srcLang, partnerId);
        }
        return cloned;
    }

    // ==================== VISIBILITY ====================
    //
    // WHY xa cache o ca ba? Bat/tat hien thi lam doi NGAY noi dung trang public. Khong xa
    // thi center bam tat, mo trang ra van thay muc do — tuong la nut hong.

    @Override
    @Transactional
    public ProgramSummary toggleProgramVisibility(Integer id, Integer partnerId) {
        AcademicProgram program = findProgramOrThrow(id, partnerId);
        program.setVisible(!program.isVisible());
        AcademicProgram saved = programRepository.save(program);
        revalidationService.invalidateByPartnerId(partnerId);
        return toProgramSummary(saved);
    }

    @Override
    @Transactional
    public CourseSummary toggleCourseVisibility(Integer id, Integer partnerId) {
        Course course = findCourseOrThrow(id, partnerId);
        course.setVisible(!course.isVisible());
        Course saved = courseRepository.save(course);
        revalidationService.invalidateByPartnerId(partnerId);
        return toCourseSummary(saved);
    }

    @Override
    @Transactional
    public LessonSummary toggleLessonVisibility(Integer id) {
        Lesson lesson = findLessonOrThrow(id);
        lesson.setVisible(!lesson.isVisible());
        Lesson saved = lessonRepository.save(lesson);
        // Lesson khong mang partnerId — lay qua khoa cha de xa dung cay tenant.
        courseRepository.findById(saved.getCourseId())
                .ifPresent(c -> revalidationService.invalidateByPartnerId(c.getPartnerId()));
        return toLessonSummary(saved);
    }

    private AcademicProgram findProgramOrThrow(Integer id, Integer partnerId) {
        return programRepository.findByIdAndPartnerId(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Program not found for ID: " + id));
    }

    private Course findCourseOrThrow(Integer id, Integer partnerId) {
        return courseRepository.findByIdAndPartnerId(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found for ID: " + id));
    }

    private Lesson findLessonOrThrow(Integer id) {
        return lessonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found for ID: " + id));
    }

    /**
     * WHY: Tạo typed CourseActivities thay vì raw JSON string.
     * Hibernate tự serialize sang JSON khi persist vào DB.
     */
    private CourseActivities buildActivities(String courseTitle, List<String> columns, List<Map<String, String>> rows) {
        if (columns == null || columns.isEmpty()) return null;
        return new CourseActivities(
                courseTitle,
                columns,
                rows != null ? rows : List.of()
        );
    }

    // ==================== MAPPERS ====================

    /**
     * Map danh sách chương trình, giữ thứ tự; số khoá đếm 1 câu GROUP BY cho cả danh sách
     * (trước: nạp hết khoá của TỪNG chương trình chỉ để đếm — docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.6).
     */
    private List<ProgramSummary> toProgramSummaries(List<AcademicProgram> programs) {
        if (programs.isEmpty()) return List.of();
        java.util.Map<Integer, Integer> courseCounts = new java.util.HashMap<>();
        for (Object[] row : courseRepository.countGroupedByProgramIdIn(
                programs.stream().map(AcademicProgram::getId).distinct().toList())) {
            courseCounts.put((Integer) row[0], ((Number) row[1]).intValue());
        }
        return programs.stream()
                .map(p -> toProgramSummary(p, courseCounts.getOrDefault(p.getId(), 0)))
                .toList();
    }

    private ProgramSummary toProgramSummary(AcademicProgram p) {
        return toProgramSummary(p, courseRepository.findByProgramId(p.getId()).size());
    }

    private ProgramSummary toProgramSummary(AcademicProgram p, int courseCount) {
        return new ProgramSummary(p.getId(), p.getPartnerId(), p.getName(), p.getDescription(), p.getImageUrl(), courseCount, p.isVisible(), p.getCreatedAt());
    }

    private CourseSummary toCourseSummary(Course c) {
        return new CourseSummary(
                c.getId(), c.getPartnerId(), c.getTitle(), c.getLevel(), c.getFileUrl(),
                c.getTotalLessons(), c.getProgramId(), c.isVisible(), toCourseInsightsMetadata(c), c.getCreatedAt()
        );
    }

    private CourseInsightsMetadata toCourseInsightsMetadata(Course course) {
        return new CourseInsightsMetadata(
                course.getMinAge(), course.getMaxAge(), course.getLevelOrder(),
                List.copyOf(course.getPrerequisiteCourseIds()),
                List.copyOf(course.getNextCourseIds()),
                List.copyOf(course.getTargetSkills()));
    }

    private LessonSummary toLessonSummary(Lesson l) {
        return new LessonSummary(l.getId(), l.getTitle(), l.getContent(), l.getDescription(), l.getCourseId(), l.isVisible(), l.getCreatedAt());
    }

    private AttachmentResponse toAttachmentResponse(Attachment a) {
        return new AttachmentResponse(a.getId(), a.getFileUrl(), a.getFileType(), a.getDescription());
    }
}
