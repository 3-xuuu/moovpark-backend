package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.AcademyCourse;
import com.moovpark.moovparkbackend.models.AcademyLesson;
import com.moovpark.moovparkbackend.models.AcademyModule;
import com.moovpark.moovparkbackend.models.enums.AcademyAccessMode;
import com.moovpark.moovparkbackend.models.enums.AcademyCourseLevel;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonType;
import com.moovpark.moovparkbackend.repositories.AcademyCourseRepository;
import com.moovpark.moovparkbackend.repositories.AcademyLessonRepository;
import com.moovpark.moovparkbackend.repositories.AcademyModuleRepository;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AcademyPublicServiceImplTest {

    private final AcademyCourseRepository courseRepository = mock(AcademyCourseRepository.class);
    private final AcademyModuleRepository moduleRepository = mock(AcademyModuleRepository.class);
    private final AcademyLessonRepository lessonRepository = mock(AcademyLessonRepository.class);
    private final AttachmentRepository attachmentRepository = mock(AttachmentRepository.class);

    private final AcademyPublicServiceImpl service = new AcademyPublicServiceImpl(
            courseRepository, moduleRepository, lessonRepository, attachmentRepository);

    @Test
    @DisplayName("Catalog public vẫn trả khoá ROLE_LOCKED")
    void catalogIncludesRoleLockedCourses() {
        AcademyCourse course = roleLockedCourse();
        when(courseRepository.findByIsPublishedTrueAndPartnerIdIsNullOrderBySortOrderAscIdDesc())
                .thenReturn(List.of(course));

        List<AcademyCourseResponse> result = service.listCatalog(null, null, "vi");

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().slug()).isEqualTo("moovpark-for-teacher");
        assertThat(result.getFirst().accessMode()).isEqualTo(AcademyAccessMode.ROLE_LOCKED);
        assertThat(result.getFirst().locked()).isFalse();
        assertThat(result.getFirst().modules()).isNull();
    }

    @Test
    @DisplayName("Landing ROLE_LOCKED có mục lục nhưng mọi contentHtml đều null")
    void landingForRoleLockedCourseReturnsLockedCurriculumOnly() {
        AcademyCourse course = roleLockedCourse();
        AcademyModule module = module();
        AcademyLesson article = lesson("teacher-attendance", "Điểm danh", false, AcademyLessonType.ARTICLE);
        AcademyLesson freePreview = lesson("teacher-preview", "Xem thử", true, AcademyLessonType.ARTICLE);

        when(courseRepository.findBySlug(course.getSlug())).thenReturn(Optional.of(course));
        when(moduleRepository.findByCourseIdOrderBySortOrderAscIdAsc(course.getId())).thenReturn(List.of(module));
        when(lessonRepository.findByModuleIdInOrderBySortOrderAscIdAsc(List.of(module.getId())))
                .thenReturn(List.of(article, freePreview));

        AcademyCourseResponse result = service.getCourseLanding(course.getSlug(), "vi");

        assertThat(result.modules()).hasSize(1);
        assertThat(result.modules().getFirst().lessons()).hasSize(2);

        var lockedLesson = result.modules().getFirst().lessons().getFirst();
        assertThat(lockedLesson.slug()).isEqualTo("teacher-attendance");
        assertThat(lockedLesson.contentHtml()).isNull();
        assertThat(lockedLesson.videoUrl()).isNull();
        assertThat(lockedLesson.attachmentUrl()).isNull();
        assertThat(lockedLesson.practicePath()).isNull();
        assertThat(lockedLesson.isFreePreview()).isFalse();

        var previewLesson = result.modules().getFirst().lessons().get(1);
        assertThat(previewLesson.slug()).isEqualTo("teacher-preview");
        assertThat(previewLesson.contentHtml()).isNull();
        assertThat(previewLesson.videoUrl()).isNull();
        assertThat(previewLesson.attachmentUrl()).isNull();
        assertThat(previewLesson.practicePath()).isNull();
        assertThat(previewLesson.isFreePreview()).isFalse();
    }

    @Test
    @DisplayName("Free preview endpoint vẫn chặn tuyệt đối khoá ROLE_LOCKED")
    void freePreviewEndpointRejectsRoleLockedCourses() {
        AcademyCourse course = roleLockedCourse();
        AcademyLesson freePreview = lesson("teacher-preview", "Xem thử", true, AcademyLessonType.ARTICLE);

        when(courseRepository.findBySlug(course.getSlug())).thenReturn(Optional.of(course));
        when(lessonRepository.findAllByCourseId(course.getId())).thenReturn(List.of(freePreview));

        assertThatThrownBy(() -> service.getFreePreviewLesson(course.getSlug(), freePreview.getSlug(), "vi"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("signing in with an eligible role");
    }

    private AcademyCourse roleLockedCourse() {
        return AcademyCourse.builder()
                .id(10)
                .slug("moovpark-for-teacher")
                .title("MoovPark cho giáo viên")
                .titleI18n(Map.of("vi", "MoovPark cho giáo viên", "en", "MoovPark for teachers"))
                .summary("Tóm tắt")
                .summaryI18n(Map.of("vi", "Tóm tắt", "en", "Summary"))
                .description("Mô tả")
                .descriptionI18n(Map.of("vi", "Mô tả", "en", "Description"))
                .audienceRoles("TEACHER")
                .accessMode(AcademyAccessMode.ROLE_LOCKED)
                .level(AcademyCourseLevel.BEGINNER)
                .sourceLang("vi")
                .isPublished(true)
                .isMandatory(false)
                .estimatedMin(30)
                .lessonCount(2)
                .sortOrder(30)
                .build();
    }

    private AcademyModule module() {
        return AcademyModule.builder()
                .id(20)
                .courseId(10)
                .title("Chương 1")
                .titleI18n(Map.of("vi", "Chương 1", "en", "Chapter 1"))
                .sortOrder(1)
                .build();
    }

    private AcademyLesson lesson(String slug, String title, boolean freePreview, AcademyLessonType type) {
        return AcademyLesson.builder()
                .id(freePreview ? 32 : 31)
                .moduleId(20)
                .slug(slug)
                .title(title)
                .titleI18n(Map.of("vi", title, "en", title))
                .lessonType(type)
                .contentHtml("## " + title + "\n\nNội dung bí mật")
                .contentHtmlI18n(Map.of("vi", "## " + title + "\n\nNội dung bí mật"))
                .practicePath("/schedule")
                .practiceLabel("Mở Schedule")
                .practiceLabelI18n(Map.of("vi", "Mở Schedule", "en", "Open Schedule"))
                .durationSec(420)
                .isFreePreview(freePreview)
                .sortOrder(freePreview ? 2 : 1)
                .build();
    }
}
