package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyModuleResponse;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AcademyCourse;
import com.moovpark.moovparkbackend.models.AcademyLesson;
import com.moovpark.moovparkbackend.models.AcademyModule;
import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.enums.AcademyAccessMode;
import com.moovpark.moovparkbackend.repositories.AcademyCourseRepository;
import com.moovpark.moovparkbackend.repositories.AcademyLessonRepository;
import com.moovpark.moovparkbackend.repositories.AcademyModuleRepository;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import com.moovpark.moovparkbackend.services.AcademyPublicService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Mặt public — không có {@code userId}, không bao giờ trả tiến độ.
 *
 * <p>WHY mục lục ở landing công khai KHÔNG trả {@code contentHtml}/{@code videoUrl}
 * của bài khoá phí? Route chi tiết bài riêng
 * ({@link #getFreePreviewLesson}) là điểm chặn DUY NHẤT — gộp nội dung vào response
 * mục lục sẽ mở một cửa thứ hai không ai nhớ khoá.</p>
 */
@Service
@RequiredArgsConstructor
public class AcademyPublicServiceImpl implements AcademyPublicService {

    private final AcademyCourseRepository courseRepository;
    private final AcademyModuleRepository moduleRepository;
    private final AcademyLessonRepository lessonRepository;
    private final AttachmentRepository attachmentRepository;

    @Override
    @Transactional(readOnly = true)
    public List<AcademyCourseResponse> listCatalog(String role, String level, String lang) {
        return courseRepository.findByIsPublishedTrueAndPartnerIdIsNullOrderBySortOrderAscIdDesc()
                .stream()
                .filter(c -> matchesRole(c, role))
                .filter(c -> level == null || level.isBlank() || level.equalsIgnoreCase(c.getLevel().name()))
                .map(c -> toCourseResponse(c, lang, null))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AcademyCourseResponse getCourseLanding(String slug, String lang) {
        AcademyCourse course = requirePublishedCourse(slug);
        return toCourseResponse(course, lang, buildTree(course, lang));
    }

    @Override
    @Transactional(readOnly = true)
    public AcademyLessonResponse getFreePreviewLesson(String courseSlug, String lessonSlug, String lang) {
        AcademyCourse course = requirePublishedCourse(courseSlug);
        AcademyLesson lesson = lessonRepository.findAllByCourseId(course.getId()).stream()
                .filter(l -> l.getSlug().equals(lessonSlug))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found '" + lessonSlug + "'"));

        // Chốt chặn thật: bài không phải xem thử KHÔNG rời khỏi backend, dù FE có
        // ẩn nút hay không. Đây là điểm khác biệt duy nhất so với luồng có đăng nhập.
        if (isRoleLocked(course)) {
            throw new ForbiddenException("This course requires signing in with an eligible role to view lessons.");
        }
        if (!Boolean.TRUE.equals(lesson.getIsFreePreview())) {
            throw new ForbiddenException("This lesson requires signing in to view.");
        }

        return toLessonResponse(lesson, lang, course.getSourceLang());
    }

    // ──────────────────────────── helpers ────────────────────────────

    private AcademyCourse requirePublishedCourse(String slug) {
        return courseRepository.findBySlug(slug)
                .filter(c -> Boolean.TRUE.equals(c.getIsPublished()) && c.getPartnerId() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found '" + slug + "'"));
    }

    /**
     * Khoá giới hạn theo vai trò vẫn được phép xuất hiện ở catalog/landing public
     * để khách thấy card và mục lục trước khi đăng nhập.
     *
     * <p>Chốt chặn nội dung nằm ở {@link #getFreePreviewLesson}: dù một bài trong
     * khoá {@code ROLE_LOCKED} bị đánh dấu free preview, endpoint xem bài vẫn trả
     * 403. Landing chỉ dùng {@link #toLockedLessonResponse} cho mục lục, nên không
     * trả {@code contentHtml}/{@code videoUrl}/{@code attachmentUrl}.</p>
     */
    private static boolean isRoleLocked(AcademyCourse course) {
        return course.getAccessMode() == AcademyAccessMode.ROLE_LOCKED;
    }

    private boolean matchesRole(AcademyCourse course, String role) {
        String roles = course.getAudienceRoles();
        if (roles == null || roles.isBlank() || role == null || role.isBlank()) return true;
        return List.of(roles.split(",")).stream()
                .map(String::trim)
                .anyMatch(r -> r.equalsIgnoreCase(role));
    }

    private List<AcademyModuleResponse> buildTree(AcademyCourse course, String lang) {
        List<AcademyModule> modules = moduleRepository.findByCourseIdOrderBySortOrderAscIdAsc(course.getId());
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

        List<AcademyModuleResponse> out = new ArrayList<>();
        for (AcademyModule m : modules) {
            List<AcademyLessonResponse> lessons = byModule.getOrDefault(m.getId(), List.of()).stream()
                    // Mục lục public: ROLE_LOCKED luôn chỉ lộ tiêu đề/thời lượng.
                    // Khoá OPEN vẫn cho xem body của bài free preview.
                    .map(l -> !isRoleLocked(course) && Boolean.TRUE.equals(l.getIsFreePreview())
                            ? toLessonResponse(l, lang, course.getSourceLang())
                            : toLockedLessonResponse(l, lang, course.getSourceLang()))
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
                c.getCoverImageUrl(), c.getAudienceRoles(), c.getAccessMode(), c.getLevel(), src,
                c.getPartnerId(), c.getIsPublished(), c.getIsMandatory(),
                c.getEstimatedMin(), c.getLessonCount(), c.getCertificateTemplateId(),
                // locked=false: hai mặt này không có khái niệm người học sai vai trò.
                c.getSortOrder(), false, modules);
    }

    private AcademyLessonResponse toLessonResponse(AcademyLesson l, String lang, String sourceLang) {
        String attachmentUrl = l.getAttachmentId() == null ? null
                : attachmentRepository.findById(l.getAttachmentId()).map(Attachment::getFileUrl).orElse(null);
        return new AcademyLessonResponse(
                l.getId(), l.getModuleId(), l.getSlug(),
                LocalizationHelper.pick(l.getTitleI18n(), l.getTitle(), lang, sourceLang),
                l.getLessonType(),
                LocalizationHelper.pick(l.getContentHtmlI18n(), l.getContentHtml(), lang, sourceLang),
                l.getVideoUrl(), l.getAttachmentId(), attachmentUrl,
                l.getPracticePath(),
                LocalizationHelper.pick(l.getPracticeLabelI18n(), l.getPracticeLabel(), lang, sourceLang),
                l.getAccessPolicy(), l.getRequiredCapabilities(),
                l.getDurationSec(), l.getIsFreePreview(), l.getSortOrder(), null,
                false, null);
    }

    /** Dòng mục lục cho bài KHÔNG xem thử — chỉ tiêu đề + thời lượng, không nội dung. */
    private AcademyLessonResponse toLockedLessonResponse(AcademyLesson l, String lang, String sourceLang) {
        return new AcademyLessonResponse(
                l.getId(), l.getModuleId(), l.getSlug(),
                LocalizationHelper.pick(l.getTitleI18n(), l.getTitle(), lang, sourceLang),
                l.getLessonType(), null, null, l.getAttachmentId(), null,
                null, null, l.getAccessPolicy(), l.getRequiredCapabilities(),
                l.getDurationSec(), false, l.getSortOrder(), null,
                true, "AUTH");
    }
}
