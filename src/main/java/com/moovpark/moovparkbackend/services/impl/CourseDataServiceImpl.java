package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.CourseDataRequests.CreateCourseDataRequest;
import com.moovpark.moovparkbackend.dto.request.CourseDataRequests.UpdateCourseDataRequest;
import com.moovpark.moovparkbackend.dto.response.CourseDataResponses.CourseDataResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CourseData;
import com.moovpark.moovparkbackend.repositories.CourseDataRepository;
import com.moovpark.moovparkbackend.services.CourseDataService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.RevalidationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CourseDataServiceImpl implements CourseDataService {

    private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024; // 5MB

    private final CourseDataRepository courseDataRepository;
    private final FileService fileService;
    private final RevalidationService revalidationService;

    @Override
    @Transactional(readOnly = true)
    public List<CourseDataResponse> getCourseDataList(Integer partnerId) {
        return courseDataRepository.findWithCourseByPartnerId(partnerId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CourseDataResponse getCourseData(Integer id, Integer partnerId) {
        return toResponse(findOrThrow(id, partnerId));
    }

    @Override
    @Transactional
    public CourseDataResponse createCourseData(CreateCourseDataRequest request, MultipartFile image, List<MultipartFile> gallery, Integer partnerId) {
        CourseData courseData = CourseData.builder()
                .partnerId(partnerId)
                .courseId(request.courseId())
                .introduction(request.introduction())
                .categoryId(request.categoryId())
                .levelId(request.levelId())
                .extraFields(request.extraFields() != null ? request.extraFields() : new java.util.HashMap<>())
                .isActive(true)
                .build();

        if (image != null && !image.isEmpty()) {
            courseData.setImageUrl(fileService.saveImageFile(image, "course-data", MAX_IMAGE_SIZE));
        } else if (request.imageUrl() != null) {
            courseData.setImageUrl(request.imageUrl());
        }
        
        if (gallery != null && !gallery.isEmpty()) {
            List<String> urls = gallery.stream()
                    .filter(f -> !f.isEmpty())
                    .map(f -> fileService.saveImageFile(f, "course-data/gallery", MAX_IMAGE_SIZE))
                    .toList();
            courseData.setGallery(urls);
        } else if (request.gallery() != null) {
            courseData.setGallery(request.gallery());
        }

        CourseDataResponse saved = toResponse(courseDataRepository.save(courseData));
        revalidationService.invalidateByPartnerId(partnerId);
        return saved;
    }

    @Override
    @Transactional
    public CourseDataResponse updateCourseData(Integer id, UpdateCourseDataRequest request, MultipartFile image, List<MultipartFile> gallery, Integer partnerId) {
        CourseData courseData = findOrThrow(id, partnerId);

        if (request.introduction() != null) courseData.setIntroduction(request.introduction());
        if (request.categoryId() != null) courseData.setCategoryId(request.categoryId());
        if (request.levelId() != null) courseData.setLevelId(request.levelId());
        if (request.extraFields() != null) courseData.setExtraFields(request.extraFields());

        if (image != null && !image.isEmpty()) {
            if (courseData.getImageUrl() != null) {
                fileService.deleteFile(courseData.getImageUrl());
            }
            courseData.setImageUrl(fileService.saveImageFile(image, "course-data", MAX_IMAGE_SIZE));
        } else if (request.imageUrl() != null) {
            courseData.setImageUrl(request.imageUrl());
        }
        
        if (gallery != null && !gallery.isEmpty()) {
            if (courseData.getGallery() != null) {
                courseData.getGallery().forEach(fileService::deleteFile);
            }
            List<String> urls = gallery.stream()
                    .filter(f -> !f.isEmpty())
                    .map(f -> fileService.saveImageFile(f, "course-data/gallery", MAX_IMAGE_SIZE))
                    .toList();
            courseData.setGallery(urls);
        } else if (request.gallery() != null) {
            courseData.setGallery(request.gallery());
        }

        CourseDataResponse saved = toResponse(courseDataRepository.save(courseData));
        revalidationService.invalidateByPartnerId(partnerId);
        return saved;
    }

    @Override
    @Transactional
    public CourseDataResponse toggleActive(Integer id, Integer partnerId) {
        CourseData courseData = findOrThrow(id, partnerId);
        courseData.setActive(!courseData.isActive());
        CourseDataResponse saved = toResponse(courseDataRepository.save(courseData));
        revalidationService.invalidateByPartnerId(partnerId);
        return saved;
    }

    @Override
    @Transactional
    public void deleteCourseData(Integer id, Integer partnerId) {
        CourseData courseData = findOrThrow(id, partnerId);
        if (courseData.getImageUrl() != null) {
            fileService.deleteFile(courseData.getImageUrl());
        }
        if (courseData.getGallery() != null) {
            courseData.getGallery().forEach(fileService::deleteFile);
        }
        courseDataRepository.delete(courseData);
        revalidationService.invalidateByPartnerId(partnerId);
    }

    private CourseData findOrThrow(Integer id, Integer partnerId) {
        return courseDataRepository.findByIdAndPartnerId(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("CourseData not found for ID: " + id));
    }

    private CourseDataResponse toResponse(CourseData cd) {
        String courseTitle = cd.getCourse() != null ? cd.getCourse().getTitle() : null;
        return new CourseDataResponse(
                cd.getId(), cd.getIntroduction(), cd.getCourseId(), courseTitle,
                cd.getCategoryId(), cd.getLevelId(), cd.getImageUrl(), cd.getGallery(), cd.isActive(),
                cd.getExtraFields(), cd.getCreatedAt(), cd.getUpdatedAt()
        );
    }
}
