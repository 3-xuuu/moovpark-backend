package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.AcademicRequests.*;
import com.moovpark.moovparkbackend.dto.response.AcademicResponses.*;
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
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                entityType, id, field, text, sourceLang, partnerId));
    }

    // ==================== PROGRAMS ====================

    @Override
    @Transactional(readOnly = true)
    public List<ProgramSummary> getPrograms(Integer partnerId) {
        return programRepository.findByPartnerId(partnerId).stream()
                .map(this::toProgramSummary)
                .toList();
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
                courses, program.getCreatedAt(), program.getUpdatedAt()
        );
    }

    // ── Teacher-scoped reads: membership thuần {root ∪ zone-assigned} (xem AcademicScopeResolver) ──

    @Override
    @Transactional(readOnly = true)
    public List<ProgramSummary> getProgramsInScope(List<Integer> partnerIds) {
        if (partnerIds == null || partnerIds.isEmpty()) return List.of();
        return programRepository.findByPartnerIdIn(partnerIds).stream()
                .map(this::toProgramSummary)
                .toList();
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
                courses, program.getCreatedAt(), program.getUpdatedAt()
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
        if (program.getImageUrl() != null) {
            fileService.deleteFile(program.getImageUrl());
        }
        programRepository.delete(program);
        revalidationService.invalidateByPartnerId(partnerId);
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
                lessons, course.getCreatedAt(), course.getUpdatedAt()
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
                lessons, course.getCreatedAt(), course.getUpdatedAt()
        );
    }

    @Override
    @Transactional
    public CourseSummary createCourse(CreateCourseRequest request, MultipartFile file, Integer partnerId) {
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
        revalidationService.invalidateByPartnerId(partnerId);
        return toCourseSummary(saved);
    }

    @Override
    @Transactional
    public CourseSummary updateCourse(Integer id, UpdateCourseRequest request, MultipartFile file, Integer partnerId) {
        Course course = findCourseOrThrow(id, partnerId);

        boolean titleChanged = request.title() != null
                && !request.title().equals(course.getTitle())
                && !request.title().isBlank();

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
        revalidationService.invalidateByPartnerId(partnerId);
        return toCourseSummary(saved);
    }

    @Override
    @Transactional
    public void deleteCourse(Integer id, Integer partnerId) {
        Course course = findCourseOrThrow(id, partnerId);
        fileService.deleteFile(course.getFileUrl());
        courseRepository.delete(course);
        revalidationService.invalidateByPartnerId(partnerId);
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
                lesson.getCourseId(), attachments, lesson.getCreatedAt(), lesson.getUpdatedAt()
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
        findLessonOrThrow(lessonId);

        String fileUrl = fileService.saveFile(file, "lesson/attachments");
        Attachment attachment = Attachment.builder()
                .attachableType(AttachableType.LESSON)
                .attachableId(lessonId)
                .fileUrl(fileUrl)
                .fileType(file.getContentType())
                .description(description)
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

    private ProgramSummary toProgramSummary(AcademicProgram p) {
        int courseCount = courseRepository.findByProgramId(p.getId()).size();
        return new ProgramSummary(p.getId(), p.getPartnerId(), p.getName(), p.getDescription(), p.getImageUrl(), courseCount, p.getCreatedAt());
    }

    private CourseSummary toCourseSummary(Course c) {
        return new CourseSummary(
                c.getId(), c.getPartnerId(), c.getTitle(), c.getLevel(), c.getFileUrl(),
                c.getTotalLessons(), c.getProgramId(), c.getCreatedAt()
        );
    }

    private LessonSummary toLessonSummary(Lesson l) {
        return new LessonSummary(l.getId(), l.getTitle(), l.getContent(), l.getDescription(), l.getCourseId(), l.getCreatedAt());
    }

    private AttachmentResponse toAttachmentResponse(Attachment a) {
        return new AttachmentResponse(a.getId(), a.getFileUrl(), a.getFileType(), a.getDescription());
    }
}
