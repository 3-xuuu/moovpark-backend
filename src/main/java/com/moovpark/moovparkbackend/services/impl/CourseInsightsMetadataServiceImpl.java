package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.AcademicRequests.UpdateCourseInsightsMetadataRequest;
import com.moovpark.moovparkbackend.dto.response.AcademicResponses.CourseInsightsMetadata;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.services.CourseInsightsMetadataService;
import com.moovpark.moovparkbackend.services.SkillDimensionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CourseInsightsMetadataServiceImpl implements CourseInsightsMetadataService {

    private final CourseRepository courseRepository;
    private final SkillDimensionService skillDimensionService;

    @Override
    @Transactional
    public CourseInsightsMetadata update(Integer courseId, Integer partnerId,
                                         UpdateCourseInsightsMetadataRequest request) {
        Course course = courseRepository.findByIdAndPartnerId(courseId, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found for ID: " + courseId));
        validateAgeRange(request.minAge(), request.maxAge());

        List<Integer> prerequisites = normalizeIds(request.prerequisiteCourseIds(), "prerequisiteCourseIds");
        List<Integer> nextCourses = normalizeIds(request.nextCourseIds(), "nextCourseIds");
        if (prerequisites.contains(courseId) || nextCourses.contains(courseId)) {
            throw new BusinessException("A course cannot reference itself as a prerequisite or next course.");
        }
        Set<Integer> overlap = new LinkedHashSet<>(prerequisites);
        overlap.retainAll(nextCourses);
        if (!overlap.isEmpty()) {
            throw new BusinessException("A course cannot be both prerequisite and next course: " + overlap);
        }
        validateRelatedCoursesInScope(partnerId, prerequisites, nextCourses);

        List<String> targetSkills = skillDimensionService.validateCanonicalKeys(request.targetSkills());
        course.setMinAge(request.minAge());
        course.setMaxAge(request.maxAge());
        course.setLevelOrder(request.levelOrder());
        course.setPrerequisiteCourseIds(prerequisites);
        course.setNextCourseIds(nextCourses);
        course.setTargetSkills(targetSkills);
        return toResponse(courseRepository.save(course));
    }

    private void validateAgeRange(Integer minAge, Integer maxAge) {
        if (minAge != null && maxAge != null && minAge > maxAge) {
            throw new BusinessException("Minimum age cannot be greater than maximum age.");
        }
    }

    private List<Integer> normalizeIds(List<Integer> ids, String field) {
        if (ids == null || ids.isEmpty()) return List.of();
        if (ids.stream().anyMatch(java.util.Objects::isNull)) {
            throw new BusinessException(field + " cannot contain null.");
        }
        return List.copyOf(new LinkedHashSet<>(ids));
    }

    @SafeVarargs
    private void validateRelatedCoursesInScope(Integer partnerId, Collection<Integer>... groups) {
        Set<Integer> allowedIds = courseRepository.findByPartnerId(partnerId).stream()
                .map(Course::getId)
                .collect(java.util.stream.Collectors.toSet());
        for (Collection<Integer> ids : groups) {
            for (Integer id : ids) {
                if (!allowedIds.contains(id)) {
                    throw new BusinessException("Related course is missing or outside tenant scope: " + id);
                }
            }
        }
    }

    private CourseInsightsMetadata toResponse(Course course) {
        return new CourseInsightsMetadata(
                course.getMinAge(), course.getMaxAge(), course.getLevelOrder(),
                List.copyOf(course.getPrerequisiteCourseIds()),
                List.copyOf(course.getNextCourseIds()),
                List.copyOf(course.getTargetSkills()));
    }
}
