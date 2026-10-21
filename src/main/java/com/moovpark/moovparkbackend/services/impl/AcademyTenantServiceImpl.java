package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.AcademyLessonRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyModuleRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyReorderRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyTenantCourseRequest;
import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyModuleResponse;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.AcademyAccessMode;
import com.moovpark.moovparkbackend.models.enums.AcademyCourseLevel;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonType;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonAccessPolicy;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.AcademyAudienceResolver;
import com.moovpark.moovparkbackend.services.AcademyTenantService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Xem {@link AcademyTenantService} — mọi hàm resolve root tenant từ
 * {@code userId} rồi verify quyền sở hữu TRƯỚC khi đọc/ghi bất kỳ course/module/
 * lesson nào.
 *
 * <p>WHY không fan-out sự kiện dịch (TranslatableContentSavedEvent) như
 * {@code AcademyAdminServiceImpl}? Khoá tenant tự tạo là nội dung NỘI BỘ, chỉ
 * hiển thị cho nhân sự trong chính tenant đó (không lên catalog public global —
 * xem {@code AcademyPublicServiceImpl} chỉ đọc {@code partnerId IS NULL}). Không
 * có lý do dịch 6 thứ tiếng cho tài liệu chỉ một đội ngũ duy nhất đọc.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AcademyTenantServiceImpl implements AcademyTenantService {

    private final AcademyCourseRepository courseRepository;
    private final AcademyModuleRepository moduleRepository;
    private final AcademyLessonRepository lessonRepository;
    private final AttachmentRepository attachmentRepository;
    private final FileService fileService;
    private final PartnerRepository partnerRepository;
    private final PlanQuotaValidator quotaValidator;

    // ──────────────────────────── COURSE ────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<AcademyCourseResponse> listCourses(Integer userId) {
        Integer rootId = resolveRootTenant(userId).getId();
        return courseRepository.findByPartnerIdOrderBySortOrderAscIdDesc(rootId).stream()
                .map(c -> toCourseResponse(c, null))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AcademyCourseResponse getCourse(Integer userId, Integer courseId) {
        AcademyCourse course = requireOwnedCourse(userId, courseId);
        return toCourseResponse(course, buildTree(course.getId()));
    }

    @Override
    @Transactional
    public AcademyCourseResponse createCourse(Integer userId, AcademyTenantCourseRequest request) {
        Partner root = resolveRootTenant(userId);
        quotaValidator.assertFeatureAllowed(PlanFeature.TENANT_ACADEMY, root.getId());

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
                .sourceLang(root.getSourceLang() != null ? root.getSourceLang() : "vi")
                .partnerId(root.getId())
                .isPublished(Boolean.TRUE.equals(request.isPublished()))
                .isMandatory(false)
                .sortOrder(request.sortOrder() != null ? request.sortOrder() : 0)
                .build();

        return toCourseResponse(courseRepository.save(course), List.of());
    }

    @Override
    @Transactional
    public AcademyCourseResponse updateCourse(Integer userId, Integer courseId, AcademyTenantCourseRequest request) {
        assertAcademyAllowed(userId);
        AcademyCourse existing = requireOwnedCourse(userId, courseId);

        if (request.title() != null) existing.setTitle(request.title());
        if (request.summary() != null) existing.setSummary(request.summary());
        if (request.description() != null) existing.setDescription(request.description());
        if (request.coverImageUrl() != null) existing.setCoverImageUrl(request.coverImageUrl());
        if (request.audienceRoles() != null) existing.setAudienceRoles(request.audienceRoles());
        if (request.accessMode() != null) existing.setAccessMode(request.accessMode());
        // Kiểm SAU khi ghép patch — xem lý do ở AcademyAdminServiceImpl#updateCourse.
        AcademyAudienceResolver.validateAuthoring(existing.getAccessMode(), existing.getAudienceRoles());
        if (request.level() != null) existing.setLevel(request.level());
        if (request.isPublished() != null) existing.setIsPublished(request.isPublished());
        if (request.sortOrder() != null) existing.setSortOrder(request.sortOrder());
        if (request.slug() != null && !request.slug().isBlank()) {
            existing.setSlug(ensureUniqueSlug(request.slug(), existing.getTitle(), courseId));
        }

        AcademyCourse saved = courseRepository.save(existing);
        return toCourseResponse(saved, buildTree(courseId));
    }

    @Override
    @Transactional
    public AcademyCourseResponse setPublished(Integer userId, Integer courseId, boolean published) {
        // Sau downgrade vẫn cho unpublish để tenant gỡ nội dung cũ.
        if (published) assertAcademyAllowed(userId);
        AcademyCourse course = requireOwnedCourse(userId, courseId);
        course.setIsPublished(published);
        return toCourseResponse(courseRepository.save(course), null);
    }

    @Override
    @Transactional
    public void deleteCourse(Integer userId, Integer courseId) {
        AcademyCourse course = requireOwnedCourse(userId, courseId);
        courseRepository.delete(course);
    }

    // ──────────────────────────── MODULE ────────────────────────────

    @Override
    @Transactional
    public AcademyModuleResponse createModule(Integer userId, AcademyModuleRequest request) {
        assertAcademyAllowed(userId);
        if (request.courseId() == null) {
            throw new IllegalArgumentException("courseId is required when creating a module");
        }
        requireOwnedCourse(userId, request.courseId());

        AcademyModule module = AcademyModule.builder()
                .courseId(request.courseId())
                .title(request.title())
                .sortOrder(request.sortOrder() != null
                        ? request.sortOrder()
                        : (int) moduleRepository.countByCourseId(request.courseId()))
                .build();

        return toModuleResponse(moduleRepository.save(module), List.of());
    }

    @Override
    @Transactional
    public AcademyModuleResponse updateModule(Integer userId, Integer moduleId, AcademyModuleRequest request) {
        assertAcademyAllowed(userId);
        AcademyModule module = requireOwnedModule(userId, moduleId);
        if (request.title() != null) module.setTitle(request.title());
        if (request.sortOrder() != null) module.setSortOrder(request.sortOrder());
        AcademyModule saved = moduleRepository.save(module);
        return toModuleResponse(saved, lessonRepository.findByModuleIdOrderBySortOrderAscIdAsc(saved.getId()));
    }

    @Override
    @Transactional
    public void deleteModule(Integer userId, Integer moduleId) {
        AcademyModule module = requireOwnedModule(userId, moduleId);
        Integer courseId = module.getCourseId();
        moduleRepository.delete(module);
        recalcCourseStats(courseId);
    }

    @Override
    @Transactional
    public void reorderModules(Integer userId, AcademyReorderRequest request) {
        assertAcademyAllowed(userId);
        if (request == null || request.items() == null) return;
        for (AcademyReorderRequest.Item item : request.items()) {
            AcademyModule module = requireOwnedModule(userId, item.id());
            module.setSortOrder(item.sortOrder());
            moduleRepository.save(module);
        }
    }

    // ──────────────────────────── LESSON ────────────────────────────

    @Override
    @Transactional
    public AcademyLessonResponse createLesson(Integer userId, AcademyLessonRequest request) {
        assertAcademyAllowed(userId);
        if (request.moduleId() == null) {
            throw new IllegalArgumentException("moduleId is required when creating a lesson");
        }
        AcademyModule module = requireOwnedModule(userId, request.moduleId());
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
                // Tenant-authored courses are already isolated by partner_id; they do not
                // participate in MoovPark's global multi-track operations course.
                .accessPolicy(AcademyLessonAccessPolicy.INHERIT_COURSE)
                .durationSec(request.durationSec() != null ? request.durationSec() : 0)
                .isFreePreview(false) // nội bộ tenant — không có mặt xem-thử công khai
                .sortOrder(request.sortOrder() != null ? request.sortOrder() : siblings.size())
                .build();

        AcademyLesson saved = lessonRepository.save(lesson);
        recalcCourseStats(module.getCourseId());
        return toLessonResponse(saved);
    }

    @Override
    @Transactional
    public AcademyLessonResponse updateLesson(Integer userId, Integer lessonId, AcademyLessonRequest request) {
        assertAcademyAllowed(userId);
        AcademyLesson existing = requireOwnedLesson(userId, lessonId);

        if (request.title() != null) existing.setTitle(request.title());
        if (request.lessonType() != null) existing.setLessonType(request.lessonType());
        if (request.contentHtml() != null) existing.setContentHtml(request.contentHtml());
        if (request.videoUrl() != null) existing.setVideoUrl(request.videoUrl());
        if (request.attachmentId() != null) existing.setAttachmentId(request.attachmentId());
        if (request.practicePath() != null) existing.setPracticePath(request.practicePath());
        if (request.practiceLabel() != null) existing.setPracticeLabel(request.practiceLabel());
        if (request.durationSec() != null) existing.setDurationSec(request.durationSec());
        if (request.sortOrder() != null) existing.setSortOrder(request.sortOrder());
        if (request.slug() != null && !request.slug().isBlank()) {
            existing.setSlug(ensureUniqueLessonSlug(existing.getModuleId(), request.slug(), existing.getTitle(), lessonId));
        }

        AcademyLesson saved = lessonRepository.save(existing);
        moduleRepository.findById(saved.getModuleId()).ifPresent(m -> recalcCourseStats(m.getCourseId()));
        return toLessonResponse(saved);
    }

    @Override
    @Transactional
    public void deleteLesson(Integer userId, Integer lessonId) {
        AcademyLesson lesson = requireOwnedLesson(userId, lessonId);
        Integer moduleId = lesson.getModuleId();
        lessonRepository.delete(lesson);
        moduleRepository.findById(moduleId).ifPresent(m -> recalcCourseStats(m.getCourseId()));
    }

    @Override
    @Transactional
    public void reorderLessons(Integer userId, AcademyReorderRequest request) {
        assertAcademyAllowed(userId);
        if (request == null || request.items() == null) return;
        for (AcademyReorderRequest.Item item : request.items()) {
            AcademyLesson lesson = requireOwnedLesson(userId, item.id());
            lesson.setSortOrder(item.sortOrder());
            lessonRepository.save(lesson);
        }
    }

    @Override
    @Transactional
    public AcademyLessonResponse uploadLessonFile(Integer userId, Integer lessonId, MultipartFile file) {
        assertAcademyAllowed(userId);
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }
        AcademyLesson lesson = requireOwnedLesson(userId, lessonId);

        Attachment oldAttachment = lesson.getAttachmentId() == null
                ? null
                : attachmentRepository.findById(lesson.getAttachmentId()).orElse(null);
        Partner root = resolveRootTenant(userId);
        long replacedBytes = oldAttachment != null && oldAttachment.getFileSize() != null
                ? oldAttachment.getFileSize() : 0L;
        quotaValidator.assertCanStoreBytes(root.getId(), file.getSize(), replacedBytes);

        if (oldAttachment != null) {
            fileService.deleteFile(oldAttachment.getFileUrl());
            attachmentRepository.delete(oldAttachment);
        }

        String fileUrl = fileService.saveFile(file, "academy-tenant");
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
        String mime = file.getContentType() == null ? "" : file.getContentType();
        if (mime.startsWith("image/")) lesson.setLessonType(AcademyLessonType.IMAGE);
        else if (mime.startsWith("video/")) lesson.setLessonType(AcademyLessonType.VIDEO);
        else lesson.setLessonType(AcademyLessonType.PDF);

        return toLessonResponse(lessonRepository.save(lesson));
    }

    // ──────────────────────────── ownership ────────────────────────────

    /**
     * Root tenant của caller. CHỈ chủ trung tâm/complex (không phải zone/chi
     * nhánh, không phải staff) mới soạn được khoá — CENTER/COMPLEX luôn là root
     * của chính mình ({@link Partner#resolveTenantRootId()}).
     */
    private Partner resolveRootTenant(Integer userId) {
        Partner partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenException("Only center/complex owners can author Academy courses."));
        if (!partner.isCenter() && !partner.isComplex()) {
            throw new ForbiddenException("Only CENTER or COMPLEX (root) accounts can author Academy courses.");
        }
        return partner;
    }

    private void assertAcademyAllowed(Integer userId) {
        Partner root = resolveRootTenant(userId);
        quotaValidator.assertFeatureAllowed(PlanFeature.TENANT_ACADEMY, root.getId());
    }

    private AcademyCourse requireOwnedCourse(Integer userId, Integer courseId) {
        Integer rootId = resolveRootTenant(userId).getId();
        AcademyCourse course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found #" + courseId));
        if (!rootId.equals(course.getPartnerId())) {
            throw new ForbiddenException("This course does not belong to your center.");
        }
        return course;
    }

    private AcademyModule requireOwnedModule(Integer userId, Integer moduleId) {
        AcademyModule module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Module not found #" + moduleId));
        requireOwnedCourse(userId, module.getCourseId());
        return module;
    }

    private AcademyLesson requireOwnedLesson(Integer userId, Integer lessonId) {
        AcademyLesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found #" + lessonId));
        requireOwnedModule(userId, lesson.getModuleId());
        return lesson;
    }

    // ──────────────────────────── mapping (mirror AcademyAdminServiceImpl) ────────────────────────────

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

    private void recalcCourseStats(Integer courseId) {
        if (courseId == null) return;
        courseRepository.findById(courseId).ifPresent(c -> {
            long count = lessonRepository.countByCourseId(courseId);
            long seconds = lessonRepository.sumDurationSecByCourseId(courseId);
            c.setLessonCount((int) count);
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
                .sorted((a, b) -> {
                    int cmp = a.getSortOrder().compareTo(b.getSortOrder());
                    return cmp != 0 ? cmp : a.getId().compareTo(b.getId());
                })
                .map(this::toLessonResponse)
                .toList();
        return new AcademyModuleResponse(m.getId(), m.getCourseId(), m.getTitle(), m.getSortOrder(), children);
    }

    private AcademyLessonResponse toLessonResponse(AcademyLesson l) {
        String attachmentUrl = null;
        if (l.getAttachmentId() != null) {
            attachmentUrl = attachmentRepository.findById(l.getAttachmentId())
                    .map(Attachment::getFileUrl).orElse(null);
        }
        return new AcademyLessonResponse(
                l.getId(), l.getModuleId(), l.getSlug(), l.getTitle(), l.getLessonType(),
                l.getContentHtml(), l.getVideoUrl(), l.getAttachmentId(), attachmentUrl,
                l.getPracticePath(), l.getPracticeLabel(),
                l.getAccessPolicy(), l.getRequiredCapabilities(),
                l.getDurationSec(), l.getIsFreePreview(), l.getSortOrder(), null,
                false, null);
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

    private String slugify(String input) {
        if (input == null) return "";
        String n = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
        return NON_SLUG.matcher(n).replaceAll("-").replaceAll("^-+|-+$", "");
    }
}
