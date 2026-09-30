package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.AcademicRequests.UpdateCourseInsightsMetadataRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.services.SkillDimensionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CourseInsightsMetadataServiceImplTest {

    private CourseRepository courseRepository;
    private SkillDimensionService skillDimensionService;
    private CourseInsightsMetadataServiceImpl service;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        skillDimensionService = mock(SkillDimensionService.class);
        service = new CourseInsightsMetadataServiceImpl(courseRepository, skillDimensionService);
    }

    @Test
    void update_normalizesAndPersistsValidatedMetadata() {
        Course target = course(10);
        when(courseRepository.findByIdAndPartnerId(10, 7)).thenReturn(Optional.of(target));
        when(courseRepository.findByPartnerId(7)).thenReturn(List.of(target, course(20), course(30)));
        when(skillDimensionService.validateCanonicalKeys(List.of(" Logic ", "collaboration")))
                .thenReturn(List.of("logic", "collaboration"));
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.update(10, 7, new UpdateCourseInsightsMetadataRequest(
                8, 12, 2, List.of(20, 20), List.of(30), List.of(" Logic ", "collaboration")));

        assertThat(result.minAge()).isEqualTo(8);
        assertThat(result.maxAge()).isEqualTo(12);
        assertThat(result.prerequisiteCourseIds()).containsExactly(20);
        assertThat(result.nextCourseIds()).containsExactly(30);
        assertThat(result.targetSkills()).containsExactly("logic", "collaboration");
        verify(courseRepository).save(target);
    }

    @Test
    void update_rejectsSelfReferenceBeforeSaving() {
        when(courseRepository.findByIdAndPartnerId(10, 7)).thenReturn(Optional.of(course(10)));

        assertThatThrownBy(() -> service.update(10, 7, request(List.of(10), List.of())))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cannot reference itself");
        verify(courseRepository, never()).save(any());
    }

    @Test
    void update_rejectsRelatedCourseOutsideTenantScope() {
        Course target = course(10);
        when(courseRepository.findByIdAndPartnerId(10, 7)).thenReturn(Optional.of(target));
        when(courseRepository.findByPartnerId(7)).thenReturn(List.of(target));

        assertThatThrownBy(() -> service.update(10, 7, request(List.of(999), List.of())))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("outside tenant scope");
        verify(courseRepository, never()).save(any());
    }

    @Test
    void update_rejectsContradictoryProgressionAndAgeRange() {
        when(courseRepository.findByIdAndPartnerId(10, 7)).thenReturn(Optional.of(course(10)));

        assertThatThrownBy(() -> service.update(10, 7, new UpdateCourseInsightsMetadataRequest(
                12, 8, 1, List.of(), List.of(), List.of())))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Minimum age");

        assertThatThrownBy(() -> service.update(10, 7, request(List.of(20), List.of(20))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("both prerequisite and next");
    }

    @Test
    void update_allowsIncompleteMetadataAndNormalizesNullCollections() {
        Course target = course(10);
        when(courseRepository.findByIdAndPartnerId(10, 7)).thenReturn(Optional.of(target));
        when(courseRepository.findByPartnerId(7)).thenReturn(List.of(target));
        when(skillDimensionService.validateCanonicalKeys(null)).thenReturn(List.of());
        when(courseRepository.save(target)).thenReturn(target);

        var result = service.update(10, 7,
                new UpdateCourseInsightsMetadataRequest(null, null, null, null, null, null));

        assertThat(result.minAge()).isNull();
        assertThat(result.maxAge()).isNull();
        assertThat(result.levelOrder()).isNull();
        assertThat(result.prerequisiteCourseIds()).isEmpty();
        assertThat(result.nextCourseIds()).isEmpty();
        assertThat(result.targetSkills()).isEmpty();
    }

    private UpdateCourseInsightsMetadataRequest request(List<Integer> prerequisites, List<Integer> next) {
        return new UpdateCourseInsightsMetadataRequest(8, 12, 1, prerequisites, next, List.of());
    }

    private Course course(int id) {
        Course course = Course.builder().partnerId(7).programId(3).title("Course " + id).build();
        course.setId(id);
        return course;
    }
}
