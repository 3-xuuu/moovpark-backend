package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.AcademyCourseRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyLessonRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyModuleRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyReorderRequest;
import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyModuleResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AcademyCourse;
import com.moovpark.moovparkbackend.models.AcademyLesson;
import com.moovpark.moovparkbackend.models.AcademyModule;
import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.enums.AcademyAccessMode;
import com.moovpark.moovparkbackend.models.enums.AcademyCourseLevel;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonType;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonAccessPolicy;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.AcademyCourseRepository;
import com.moovpark.moovparkbackend.repositories.AcademyLessonRepository;
import com.moovpark.moovparkbackend.repositories.AcademyModuleRepository;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import com.moovpark.moovparkbackend.services.AcademyAdminService;
import com.moovpark.moovparkbackend.services.AcademyAudienceResolver;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Soạn thảo nội dung Academy. Mirror {@link BlogServiceImpl}: ghi nội dung nguồn
 * rồi fan-out sự kiện dịch, để TranslationListener điền các cột {@code *_i18n}.
 *
 * <p>WHY denormalize {@code lessonCount}/{@code estimatedMin} ngay tại đây thay vì
 * để trigger DB? → Logic nằm cùng chỗ với code sinh ra thay đổi, đọc được bằng
 * mắt khi debug, và không cần migration mỗi lần đổi cách tính.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AcademyAdminServiceImpl implements AcademyAdminService {

    /** entityType dùng trong TranslatableContentSavedEvent — phải khớp switch ở TranslationListener. */
    private static final String ET_COURSE = "academy_course";
    private static final String ET_MODULE = "academy_module";
    private static final String ET_LESSON = "academy_lesson";

    private final AcademyCourseRepository courseRepository;
    private final AcademyModuleRepository moduleRepository;
    private final AcademyLessonRepository lessonRepository;
    private final AttachmentRepository attachmentRepository;
    private final FileService fileService;
    private final ApplicationEventPublisher eventPublisher;
    private final PlanQuotaValidator quotaValidator;

    // ──────────────────────────── COURSE ────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<AcademyCourseResponse> listCourses(Integer partnerId) {
        List<AcademyCourse> courses = (partnerId == null)
                ? courseRepository.findByPartnerIdIsNullOrderBySortOrderAscIdDesc()
                : courseRepository.findByPartnerIdOrderBySortOrderAscIdDesc(partnerId);
        // Danh sách → không kèm cây chương/bài (tránh N+1 và response phình).
        return courses.stream().map(c -> toCourseResponse(c, null)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AcademyCourseResponse getCourse(Integer id) {
        AcademyCourse course = requireCourse(id);
        return toCourseResponse(course, buildTree(id));
    }

    @Override
    @Transactional
    public AcademyCourseResponse createCourse(AcademyCourseRequest request) {
        AcademyAccessMode accessMode = request.accessMode() != null
                ? request.accessMode() : AcademyAccessMode.OPEN;
        AcademyAudienceResolver.validateAuthoring(accessMode, request.audienceRoles());

        AcademyCourse course = AcademyCourse.builder()
                .slug(ensureUniqueSlug(request.slug(), request.title(), null))
                .title(request.title())
                .summary(request.summary())
                .description(request.description())
                .coverImageUrl(request.coverImageUrl())
                .audienceRoles(request.audienceRoles())
                .accessMode(accessMode)
                .level(request.level() != null ? request.level() : AcademyCourseLevel.BEGINNER)
                .isPublished(Boolean.TRUE.equals(request.isPublished()))
                .isMandatory(Boolean.TRUE.equals(request.isMandatory()))
                .certificateTemplateId(request.certificateTemplateId())
                .sortOrder(request.sortOrder() != null ? request.sortOrder() : 0)
                .build();

        AcademyCourse saved = courseRepository.save(course);
        translateCourse(saved, true, true, true);
        return toCourseResponse(saved, List.of());
    }

    @Override
    @Transactional
    public AcademyCourseResponse updateCourse(Integer id, AcademyCourseRequest request) {
        AcademyCourse existing = requireCourse(id);

        // So sánh TRƯỚC khi ghi đè để biết field nào thực sự đổi → chỉ dịch lại field đó.
        boolean titleChanged = changed(request.title(), existing.getTitle());
        boolean summaryChanged = changed(request.summary(), existing.getSummary());
        boolean descChanged = changed(request.description(), existing.getDescription());

        if (request.title() != null) existing.setTitle(request.title());
        if (request.summary() != null) existing.setSummary(request.summary());
        if (request.description() != null) existing.setDescription(request.description());
        if (request.coverImageUrl() != null) existing.setCoverImageUrl(request.coverImageUrl());
        if (request.audienceRoles() != null) existing.setAudienceRoles(request.audienceRoles());
        if (request.accessMode() != null) existing.setAccessMode(request.accessMode());
        // Kiểm SAU khi ghép patch: request có thể chỉ gửi accessMode, vai trò nằm
        // sẵn ở bản ghi cũ (và ngược lại). Kiểm trên riêng payload sẽ báo sai.
        AcademyAudienceResolver.validateAuthoring(existing.getAccessMode(), existing.getAudienceRoles());
        if (request.level() != null) existing.setLevel(request.level());
        if (request.isPublished() != null) existing.setIsPublished(request.isPublished());
        if (request.isMandatory() != null) existing.setIsMandatory(request.isMandatory());
        if (request.certificateTemplateId() != null) existing.setCertificateTemplateId(request.certificateTemplateId());
        if (request.sortOrder() != null) existing.setSortOrder(request.sortOrder());
        if (request.slug() != null && !request.slug().isBlank()) {
            existing.setSlug(ensureUniqueSlug(request.slug(), existing.getTitle(), id));
        }

        AcademyCourse saved = courseRepository.save(existing);
        translateCourse(saved, titleChanged, summaryChanged, descChanged);
        return toCourseResponse(saved, buildTree(id));
    }

    @Override
    @Transactional
    public AcademyCourseResponse setPublished(Integer id, boolean published) {
        AcademyCourse course = requireCourse(id);
        course.setIsPublished(published);
        return toCourseResponse(courseRepository.save(course), null);
    }

    @Override
    @Transactional
    public void deleteCourse(Integer id) {
        AcademyCourse course = requireCourse(id);
        // FK ON DELETE CASCADE dọn module/lesson/enrollment/progress ở tầng DB.
        courseRepository.delete(course);
        log.info("Academy course #{} ({}) deleted", id, course.getSlug());
    }

    @Override
    @Transactional
    public void reorderCourses(AcademyReorderRequest request) {
        if (request == null || request.items() == null) return;
        // Nạp trước cả lô 1 câu → findById trong vòng lặp trúng cache cấp 1.
        courseRepository.findAllById(request.items().stream().map(AcademyReorderRequest.Item::id)
                .filter(java.util.Objects::nonNull).distinct().toList());
        for (AcademyReorderRequest.Item item : request.items()) {
            courseRepository.findById(item.id()).ifPresent(c -> {
                c.setSortOrder(item.sortOrder());
                courseRepository.save(c);
            });
        }
    }

    // ──────────────────────────── MODULE ────────────────────────────

    @Override
    @Transactional
    public AcademyModuleResponse createModule(AcademyModuleRequest request) {
        if (request.courseId() == null) {
            throw new IllegalArgumentException("courseId is required when creating a module");
        }
        requireCourse(request.courseId());

        AcademyModule module = AcademyModule.builder()
                .courseId(request.courseId())
                .title(request.title())
                // Không truyền sortOrder → đẩy xuống cuối danh sách hiện có.
                .sortOrder(request.sortOrder() != null
                        ? request.sortOrder()
                        : (int) moduleRepository.countByCourseId(request.courseId()))
                .build();

        AcademyModule saved = moduleRepository.save(module);
        publishTranslate(ET_MODULE, saved.getId(), "title", saved.getTitle());
        return toModuleResponse(saved, List.of());
    }

    @Override
    @Transactional
    public AcademyModuleResponse updateModule(Integer id, AcademyModuleRequest request) {
        AcademyModule existing = moduleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Module not found #" + id));

        boolean titleChanged = changed(request.title(), existing.getTitle());
        if (request.title() != null) existing.setTitle(request.title());
        if (request.sortOrder() != null) existing.setSortOrder(request.sortOrder());

        AcademyModule saved = moduleRepository.save(existing);
        if (titleChanged) publishTranslate(ET_MODULE, saved.getId(), "title", saved.getTitle());
        return toModuleResponse(saved, lessonsOf(saved.getId()));
    }

    @Override
    @Transactional
    public void deleteModule(Integer id) {
        AcademyModule module = moduleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Module not found #" + id));
        Integer courseId = module.getCourseId();
        moduleRepository.delete(module);
        recalcCourseStats(courseId);
    }

    @Override
    @Transactional
    public void reorderModules(AcademyReorderRequest request) {
        if (request == null || request.items() == null) return;
        // Nạp trước cả lô 1 câu → findById trong vòng lặp trúng cache cấp 1.
        moduleRepository.findAllById(request.items().stream().map(AcademyReorderRequest.Item::id)
                .filter(java.util.Objects::nonNull).distinct().toList());
        for (AcademyReorderRequest.Item item : request.items()) {
            moduleRepository.findById(item.id()).ifPresent(m -> {
                m.setSortOrder(item.sortOrder());
                moduleRepository.save(m);
            });
        }
    }

    // ──────────────────────────── LESSON ────────────────────────────

    @Override
    @Transactional
    public AcademyLessonResponse createLesson(AcademyLessonRequest request) {
        if (request.moduleId() == null) {
            throw new IllegalArgumentException("moduleId is required when creating a lesson");
        }
        AcademyModule module = moduleRepository.findById(request.moduleId())
                .orElseThrow(() -> new ResourceNotFoundException("Module not found #" + request.moduleId()));

        List<AcademyLesson> siblings = lessonRepository.findByModuleIdOrderBySortOrderAscIdAsc(module.getId());

        AcademyLesson lesson = AcademyLesson.builder()
                .moduleId(module.getId())
                .slug(ensureUniqueLessonSlug(module.getId(), request.slug(), request.title(), null))
                .title(request.title())
                .lessonType(request.lessonType() != null ? request.lessonType() : AcademyLessonType.ARTICLE)
                .contentHtml(request.contentHtml())
                .videoUrl(request.videoUrl())
                .attachmentId(request.attachmentId())
                .practicePath(request.practicePath())
                .practiceLabel(request.practiceLabel())
                .accessPolicy(request.accessPolicy() != null
                        ? request.accessPolicy() : AcademyLessonAccessPolicy.INHERIT_COURSE)
                .requiredCapabilities(request.requiredCapabilities())
                .durationSec(request.durationSec() != null ? request.durationSec() : 0)
                .isFreePreview(Boolean.TRUE.equals(request.isFreePreview()))
                .sortOrder(request.sortOrder() != null ? request.sortOrder() : siblings.size())
                .build();

        AcademyLesson saved = lessonRepository.save(lesson);
        translateLesson(saved, true, true, true);
        recalcCourseStats(module.getCourseId());
        return toLessonResponse(saved, true);
    }

    @Override
    @Transactional
    public AcademyLessonResponse updateLesson(Integer id, AcademyLessonRequest request) {
        AcademyLesson existing = requireLesson(id);

        boolean titleChanged = changed(request.title(), existing.getTitle());
        boolean contentChanged = changed(request.contentHtml(), existing.getContentHtml());
        boolean practiceLabelChanged = changed(request.practiceLabel(), existing.getPracticeLabel());

        if (request.title() != null) existing.setTitle(request.title());
        if (request.lessonType() != null) existing.setLessonType(request.lessonType());
        if (request.contentHtml() != null) existing.setContentHtml(request.contentHtml());
        if (request.videoUrl() != null) existing.setVideoUrl(request.videoUrl());
        if (request.attachmentId() != null) existing.setAttachmentId(request.attachmentId());
        if (request.practicePath() != null) existing.setPracticePath(request.practicePath());
        if (request.practiceLabel() != null) existing.setPracticeLabel(request.practiceLabel());
        if (request.accessPolicy() != null) existing.setAccessPolicy(request.accessPolicy());
        if (request.requiredCapabilities() != null) existing.setRequiredCapabilities(request.requiredCapabilities());
        if (request.durationSec() != null) existing.setDurationSec(request.durationSec());
        if (request.isFreePreview() != null) existing.setIsFreePreview(request.isFreePreview());
        if (request.sortOrder() != null) existing.setSortOrder(request.sortOrder());
        if (request.slug() != null && !request.slug().isBlank()) {
            existing.setSlug(ensureUniqueLessonSlug(existing.getModuleId(), request.slug(), existing.getTitle(), id));
        }

        AcademyLesson saved = lessonRepository.save(existing);
        translateLesson(saved, titleChanged, contentChanged, practiceLabelChanged);
        moduleRepository.findById(saved.getModuleId())
                .ifPresent(m -> recalcCourseStats(m.getCourseId()));
        return toLessonResponse(saved, true);
    }

    @Override
    @Transactional
    public void deleteLesson(Integer id) {
        AcademyLesson lesson = requireLesson(id);
        Integer moduleId = lesson.getModuleId();
        lessonRepository.delete(lesson);
        moduleRepository.findById(moduleId).ifPresent(m -> recalcCourseStats(m.getCourseId()));
    }

    @Override
    @Transactional
    public AcademyLessonResponse uploadLessonFile(Integer lessonId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }
        AcademyLesson lesson = requireLesson(lessonId);

        AcademyModule module = moduleRepository.findById(lesson.getModuleId())
                .orElseThrow(() -> new ResourceNotFoundException("Module not found for lesson #" + lessonId));
        AcademyCourse course = requireCourse(module.getCourseId());
        Attachment oldAttachment = lesson.getAttachmentId() == null
                ? null
                : attachmentRepository.findById(lesson.getAttachmentId()).orElse(null);

        // Khoá global (partnerId=null) là tài sản nền tảng. Khi SYSTEM_ADMIN
        // soạn hộ khoá thuộc tenant, file vẫn phải dùng quota của tenant đó.
        if (course.getPartnerId() != null) {
            long replacedBytes = oldAttachment != null && oldAttachment.getFileSize() != null
                    ? oldAttachment.getFileSize() : 0L;
            quotaValidator.assertCanStoreBytes(course.getPartnerId(), file.getSize(), replacedBytes);
        }

        if (oldAttachment != null) {
            fileService.deleteFile(oldAttachment.getFileUrl());
            attachmentRepository.delete(oldAttachment);
        }

        String fileUrl = fileService.saveFile(file, "academy");
        Attachment attachment = attachmentRepository.save(Attachment.builder()
                .attachableType(AttachableType.ACADEMY_LESSON)
                .attachableId(lessonId)
                .fileUrl(fileUrl)
                .fileType(file.getContentType())
                .description(file.getOriginalFilename())
                .fileSize(file.getSize())
                .language("all")
                .build());

        lesson.setAttachmentId(attachment.getId());
        // Suy loại bài từ MIME để người soạn không phải chọn tay rồi chọn sai.
        String mime = file.getContentType() == null ? "" : file.getContentType();
        if (mime.startsWith("image/")) {
            lesson.setLessonType(AcademyLessonType.IMAGE);
            lesson.setVideoUrl(null); // dọn videoUrl cũ nếu bài từng là video, đổi loại file
        } else if (mime.startsWith("video/")) {
            lesson.setLessonType(AcademyLessonType.VIDEO);
            // WHY bắt buộc set videoUrl ở đây: LessonBody (FE) chỉ render player khi
            // videoUrl khác null — thiếu dòng này thì video tự host lên xong không ai
            // xem được, màn hình trắng. attachmentUrl (PDF/ảnh) không dùng cho video.
            lesson.setVideoUrl(fileUrl);
        } else {
            lesson.setLessonType(AcademyLessonType.PDF);
            lesson.setVideoUrl(null);
        }

        return toLessonResponse(lessonRepository.save(lesson), true);
    }

    @Override
    @Transactional
    public void reorderLessons(AcademyReorderRequest request) {
        if (request == null || request.items() == null) return;
        // Nạp trước cả lô 1 câu → findById trong vòng lặp trúng cache cấp 1.
        lessonRepository.findAllById(request.items().stream().map(AcademyReorderRequest.Item::id)
                .filter(java.util.Objects::nonNull).distinct().toList());
        for (AcademyReorderRequest.Item item : request.items()) {
            lessonRepository.findById(item.id()).ifPresent(l -> {
                l.setSortOrder(item.sortOrder());
                lessonRepository.save(l);
            });
        }
    }

    // ──────────────────────────── helpers ────────────────────────────

    private AcademyCourse requireCourse(Integer id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found #" + id));
    }

    private AcademyLesson requireLesson(Integer id) {
        return lessonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found #" + id));
    }

    /**
     * Dựng cây chương→bài bằng ĐÚNG 2 query (1 module + 1 lesson), không phải 1+N.
     *
     * <p>Danh sách moduleIds rỗng phải chặn trước: {@code IN ()} rỗng là lỗi cú
     * pháp trên PostgreSQL.</p>
     */
    private List<AcademyModuleResponse> buildTree(Integer courseId) {
        List<AcademyModule> modules = moduleRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
        if (modules.isEmpty()) return List.of();

        List<Integer> moduleIds = modules.stream().map(AcademyModule::getId).toList();
        Map<Integer, List<AcademyLesson>> byModule = lessonRepository
                .findByModuleIdInOrderBySortOrderAscIdAsc(moduleIds)
                .stream()
                .collect(Collectors.groupingBy(AcademyLesson::getModuleId));

        // Nạp trước attachment của cả cây trong 1 câu: findById từng bài ở toLessonResponse sau đó
        // trúng cache cấp 1 của transaction thay vì 1 câu mỗi bài (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.7).
        attachmentRepository.findAllById(byModule.values().stream().flatMap(List::stream)
                .map(AcademyLesson::getAttachmentId).filter(java.util.Objects::nonNull).distinct().toList());

        return modules.stream()
                .map(m -> toModuleResponse(m, byModule.getOrDefault(m.getId(), List.of())))
                .toList();
    }

    private List<AcademyLesson> lessonsOf(Integer moduleId) {
        return lessonRepository.findByModuleIdOrderBySortOrderAscIdAsc(moduleId);
    }

    /** Cập nhật 2 cột denormalize sau mỗi thay đổi cấu trúc bài học. */
    private void recalcCourseStats(Integer courseId) {
        if (courseId == null) return;
        courseRepository.findById(courseId).ifPresent(c -> {
            long count = lessonRepository.countByCourseId(courseId);
            long seconds = lessonRepository.sumDurationSecByCourseId(courseId);
            c.setLessonCount((int) count);
            // Làm tròn LÊN: 90 giây phải hiện "2 phút", không phải "1 phút".
            c.setEstimatedMin((int) Math.ceil(seconds / 60.0));
            courseRepository.save(c);
        });
    }

    private AcademyCourseResponse toCourseResponse(AcademyCourse c, List<AcademyModuleResponse> modules) {
        return new AcademyCourseResponse(
                c.getId(), c.getSlug(), c.getTitle(), c.getSummary(), c.getDescription(),
                c.getCoverImageUrl(), c.getAudienceRoles(), c.getAccessMode(), c.getLevel(), c.getSourceLang(),
                c.getPartnerId(), c.getIsPublished(), c.getIsMandatory(),
                c.getEstimatedMin(), c.getLessonCount(), c.getCertificateTemplateId(),
                // locked=false: hai mặt này không có khái niệm người học sai vai trò.
                c.getSortOrder(), false, modules);
    }

    private AcademyModuleResponse toModuleResponse(AcademyModule m, List<AcademyLesson> lessons) {
        List<AcademyLessonResponse> children = lessons.stream()
                .sorted(Comparator.comparing(AcademyLesson::getSortOrder)
                        .thenComparing(AcademyLesson::getId))
                .map(l -> toLessonResponse(l, true))
                .toList();
        return new AcademyModuleResponse(m.getId(), m.getCourseId(), m.getTitle(), m.getSortOrder(), children);
    }

    /**
     * @param includeContent admin luôn true. Tham số tồn tại để service dành cho
     *                       người học tái dụng được mapper này ở ngữ cảnh mục lục.
     */
    private AcademyLessonResponse toLessonResponse(AcademyLesson l, boolean includeContent) {
        String attachmentUrl = null;
        if (l.getAttachmentId() != null) {
            attachmentUrl = attachmentRepository.findById(l.getAttachmentId())
                    .map(Attachment::getFileUrl)
                    .orElse(null);
        }
        return new AcademyLessonResponse(
                l.getId(), l.getModuleId(), l.getSlug(), l.getTitle(), l.getLessonType(),
                includeContent ? l.getContentHtml() : null,
                l.getVideoUrl(), l.getAttachmentId(), attachmentUrl,
                l.getPracticePath(), l.getPracticeLabel(),
                l.getAccessPolicy(), l.getRequiredCapabilities(),
                l.getDurationSec(), l.getIsFreePreview(), l.getSortOrder(),
                null, false, null);
    }

    private void translateCourse(AcademyCourse c, boolean title, boolean summary, boolean description) {
        if (title) publishTranslate(ET_COURSE, c.getId(), "title", c.getTitle());
        if (summary) publishTranslate(ET_COURSE, c.getId(), "summary", c.getSummary());
        if (description) publishTranslate(ET_COURSE, c.getId(), "description", c.getDescription());
    }

    private void translateLesson(AcademyLesson l, boolean title, boolean content, boolean practiceLabel) {
        if (title) publishTranslate(ET_LESSON, l.getId(), "title", l.getTitle());
        if (content) publishTranslate(ET_LESSON, l.getId(), "contentHtml", l.getContentHtml());
        if (practiceLabel) publishTranslate(ET_LESSON, l.getId(), "practiceLabel", l.getPracticeLabel());
    }

    /**
     * partnerId = null vì khoá Academy do MoovPark phát hành, không thuộc tenant nào.
     * TranslationListener sẽ fallback source lang về "vi".
     */
    private void publishTranslate(String entityType, Integer entityId, String field, String text) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                entityType, entityId, field, text, null, null));
    }

    private boolean changed(String incoming, String current) {
        return incoming != null && !incoming.isBlank() && !incoming.equals(current);
    }

    // ──────────────────────────── slug ────────────────────────────

    private static final Pattern NON_SLUG = Pattern.compile("[^a-z0-9]+");

    private String ensureUniqueSlug(String rawSlug, String title, Integer excludeId) {
        String base = slugify((rawSlug != null && !rawSlug.isBlank()) ? rawSlug : title);
        if (base.isBlank()) base = "khoa-hoc";
        String candidate = base;
        int n = 2;
        while (true) {
            var found = courseRepository.findBySlug(candidate);
            boolean taken = found.isPresent() && !found.get().getId().equals(excludeId);
            if (!taken) return candidate;
            candidate = base + "-" + n++;
        }
    }

    private String ensureUniqueLessonSlug(Integer moduleId, String rawSlug, String title, Integer excludeId) {
        String base = slugify((rawSlug != null && !rawSlug.isBlank()) ? rawSlug : title);
        if (base.isBlank()) base = "bai-hoc";
        String candidate = base;
        int n = 2;
        while (true) {
            var found = lessonRepository.findByModuleIdAndSlug(moduleId, candidate);
            boolean taken = found.isPresent() && !found.get().getId().equals(excludeId);
            if (!taken) return candidate;
            candidate = base + "-" + n++;
        }
    }

    /** Bỏ dấu tiếng Việt + đ/Đ trước khi rút gọn về [a-z0-9-]. */
    private String slugify(String input) {
        if (input == null) return "";
        String n = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
        return NON_SLUG.matcher(n).replaceAll("-").replaceAll("^-+|-+$", "");
    }
}
