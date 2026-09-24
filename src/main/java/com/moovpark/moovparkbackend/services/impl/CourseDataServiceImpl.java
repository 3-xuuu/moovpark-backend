package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.CourseDataRequests.CreateCourseDataRequest;
import com.moovpark.moovparkbackend.dto.request.CourseDataRequests.UpdateCourseDataRequest;
import com.moovpark.moovparkbackend.dto.response.CourseDataResponses.CourseDataResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CourseData;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.CourseDataRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CourseDataService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.CourseExtraFieldsI18n;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class CourseDataServiceImpl implements CourseDataService {

    private static final long MAX_IMAGE_SIZE = 10 * 1024 * 1024; // 10MB

    private final CourseDataRepository courseDataRepository;
    private final FileService fileService;
    private final RevalidationService revalidationService;
    private final ApplicationEventPublisher eventPublisher;
    private final PartnerRepository partnerRepository;

    /**
     * Resolve sourceLang tu Partner cha — mirror EventServiceImpl pattern.
     * WHY: CourseData khong co sourceLang rieng → de listener tu fallback chain ve
     *      Partner.sourceLang la canonical truth tai tenant level.
     */
    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(Partner::getSourceLang).orElse(null);
    }

    private void publishTranslate(Integer courseDataId, String field, String text, String sourceLang, Integer partnerId) {
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "course_data", courseDataId, field, text, sourceLang, partnerId));
    }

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

        CourseData savedEntity = courseDataRepository.save(courseData);
        revalidationService.invalidateByPartnerId(partnerId);
        // Fanout dich introduction (neu co) — async sau commit, khong giu API request.
        String srcLang = resolveSourceLang(partnerId);
        publishTranslate(savedEntity.getId(), "introduction", savedEntity.getIntroduction(), srcLang, partnerId);
        CourseExtraFieldsI18n.translatableTexts(savedEntity.getExtraFields()).forEach((field, text) ->
                publishTranslate(savedEntity.getId(), field, text, srcLang, partnerId));
        return toResponse(savedEntity);
    }

    @Override
    @Transactional
    public CourseDataResponse updateCourseData(Integer id, UpdateCourseDataRequest request, MultipartFile image, List<MultipartFile> gallery, Integer partnerId) {
        CourseData courseData = findOrThrow(id, partnerId);

        // Track field translatable thay doi → publish sau khi save de tranh dich khi user
        // chi update image/category. Compare truoc khi setter de detect change.
        boolean introChanged = false;
        Map<String, String> oldExtraTexts = CourseExtraFieldsI18n.translatableTexts(courseData.getExtraFields());
        if (request.introduction() != null) {
            introChanged = !request.introduction().equals(courseData.getIntroduction());
            courseData.setIntroduction(request.introduction());
        }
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

        CourseData savedEntity = courseDataRepository.save(courseData);
        revalidationService.invalidateByPartnerId(partnerId);
        if (introChanged) {
            String srcLang = resolveSourceLang(partnerId);
            publishTranslate(savedEntity.getId(), "introduction", savedEntity.getIntroduction(), srcLang, partnerId);
        }
        if (request.extraFields() != null) {
            String srcLang = resolveSourceLang(partnerId);
            Map<String, String> newExtraTexts = CourseExtraFieldsI18n.translatableTexts(savedEntity.getExtraFields());
            HashSet<String> keys = new HashSet<>(oldExtraTexts.keySet());
            keys.addAll(newExtraTexts.keySet());
            keys.stream().filter(key -> !Objects.equals(oldExtraTexts.get(key), newExtraTexts.get(key)))
                    .forEach(key -> publishTranslate(savedEntity.getId(), key, newExtraTexts.get(key), srcLang, partnerId));
        }
        return toResponse(savedEntity);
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
