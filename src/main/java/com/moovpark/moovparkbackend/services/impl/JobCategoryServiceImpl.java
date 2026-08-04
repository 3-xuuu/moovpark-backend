package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.JobCategoryRequests.CreateJobCategoryRequest;
import com.moovpark.moovparkbackend.dto.request.JobCategoryRequests.UpdateJobCategoryRequest;
import com.moovpark.moovparkbackend.dto.response.JobCategoryResponses.JobCategoryAdminView;
import com.moovpark.moovparkbackend.dto.response.JobCategoryResponses.JobCategoryView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.repositories.JobCategoryRepository;
import com.moovpark.moovparkbackend.services.JobCategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class JobCategoryServiceImpl implements JobCategoryService {

    private final JobCategoryRepository jobCategoryRepository;

    @Override
    @Transactional(readOnly = true)
    public List<JobCategoryView> listActive(String lang, String groupCode) {
        return jobCategoryRepository.findByIsActiveTrueOrderByGroupCodeAscSortOrderAsc().stream()
                .filter(c -> groupCode == null || groupCode.isBlank() || c.getGroupCode().equals(groupCode))
                .map(c -> toView(c, lang))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobCategoryAdminView> listAllForAdmin() {
        return jobCategoryRepository.findAllByOrderByGroupCodeAscSortOrderAsc().stream()
                .map(this::toAdminView)
                .toList();
    }

    @Override
    @Transactional
    public JobCategoryAdminView create(CreateJobCategoryRequest request) {
        if (jobCategoryRepository.existsByCode(request.code())) {
            throw new BusinessException("Code already exists: " + request.code());
        }
        if (jobCategoryRepository.existsBySlug(request.slug())) {
            throw new BusinessException("Slug already exists: " + request.slug());
        }

        var category = JobCategory.builder()
                .groupCode(request.groupCode())
                .code(request.code())
                .slug(request.slug())
                .name(request.name())
                .nameI18n(request.nameI18n())
                .track(request.track())
                // Category track=TEACHER khong gan role he thong nao — Teacher
                // khong di qua StaffRole (xem JobCategory.track).
                .defaultStaffRole(request.track() == JobCategoryTrack.TEACHER ? null : request.defaultStaffRole())
                .needsSystemAccount(request.needsSystemAccount() == null || request.needsSystemAccount())
                .sortOrder(request.sortOrder() == null ? 0 : request.sortOrder())
                .build();

        jobCategoryRepository.save(category);
        return toAdminView(category);
    }

    @Override
    @Transactional
    public JobCategoryAdminView update(Integer id, UpdateJobCategoryRequest request) {
        var category = jobCategoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job category not found: " + id));

        if (request.groupCode() != null) category.setGroupCode(request.groupCode());
        if (request.name() != null) category.setName(request.name());
        if (request.nameI18n() != null) category.setNameI18n(request.nameI18n());
        if (request.track() != null) category.setTrack(request.track());
        if (request.track() == JobCategoryTrack.TEACHER) {
            // Đổi sang track TEACHER thì defaultStaffRole cũ phải biến mất, kẻo
            // form hire/tạo staff vẫn gợi ý role cho 1 nghề giờ đã là giáo viên.
            category.setDefaultStaffRole(null);
        } else if (request.defaultStaffRole() != null) {
            category.setDefaultStaffRole(request.defaultStaffRole());
        }
        if (request.needsSystemAccount() != null) category.setNeedsSystemAccount(request.needsSystemAccount());
        if (request.sortOrder() != null) category.setSortOrder(request.sortOrder());
        if (request.isActive() != null) category.setActive(request.isActive());

        jobCategoryRepository.save(category);
        return toAdminView(category);
    }

    private JobCategoryView toView(JobCategory c, String lang) {
        return new JobCategoryView(
                c.getId(), c.getGroupCode(), c.getCode(), c.getSlug(), c.resolveName(lang),
                c.getTrack(), c.getDefaultStaffRole(), c.isNeedsSystemAccount(), c.getSortOrder(), c.isActive()
        );
    }

    private JobCategoryAdminView toAdminView(JobCategory c) {
        return new JobCategoryAdminView(
                c.getId(), c.getGroupCode(), c.getCode(), c.getSlug(), c.getName(), c.getNameI18n(),
                c.getTrack(), c.getDefaultStaffRole(), c.isNeedsSystemAccount(), c.getSortOrder(), c.isActive()
        );
    }
}
