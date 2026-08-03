package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.JobPostRequests.CreateJobPostRequest;
import com.moovpark.moovparkbackend.dto.request.JobPostRequests.UpdateJobPostRequest;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.JobRoleKind;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import com.moovpark.moovparkbackend.utils.SlugGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobPostServiceImpl implements JobPostService {

    private final JobPostRepository jobPostRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final PartnerRepository partnerRepository;
    private final PlanQuotaValidator quotaValidator;

    // ══════════════════════════════════════════════════════════
    //                    PARTNER ADMIN
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional
    public JobPostSummary createJobPost(CreateJobPostRequest request, Integer partnerId) {
        guardRecruitmentFeature(partnerId);
        quotaValidator.assertCanAdd(QuotaResource.JOB_POST, partnerId);

        var jobPost = JobPost.builder()
                .partnerId(partnerId)
                .roleKind(request.roleKind())
                .roleOther(normalizeRoleOther(request.roleKind(), request.roleOther()))
                .title(request.title())
                .slug(generateUniqueSlug(request.title()))
                .employmentType(request.employmentType())
                .salaryMin(request.salaryMin())
                .salaryMax(request.salaryMax())
                .salaryCurrency(request.salaryCurrency())
                .country(normalizeCountry(request.country()))
                .province(request.province())
                .description(request.description())
                .requirements(joinLines(request.requirements()))
                .benefits(joinLines(request.benefits()))
                .status(JobPostStatus.DRAFT)
                .viewCount(0)
                .build();
        jobPostRepository.save(jobPost);

        log.info("JobPost created: id={}, partner={}, title={}", jobPost.getId(), partnerId, jobPost.getTitle());
        return toSummary(jobPost, 0);
    }

    @Override
    @Transactional
    public JobPostDetail updateJobPost(Integer id, UpdateJobPostRequest request, Integer partnerId) {
        var jobPost = findOwnedJobPost(id, partnerId);

        if (request.roleKind() != null) jobPost.setRoleKind(request.roleKind());
        // Đổi sang vai trò hệ thống thì roleOther cũ phải biến mất, kẻo tin hiện
        // nhãn "Bảo vệ" trong khi roleKind đã là TEACHER.
        jobPost.setRoleOther(normalizeRoleOther(jobPost.getRoleKind(), request.roleOther()));
        if (request.title() != null) jobPost.setTitle(request.title());
        if (request.employmentType() != null) jobPost.setEmploymentType(request.employmentType());
        if (request.salaryMin() != null) jobPost.setSalaryMin(request.salaryMin());
        if (request.salaryMax() != null) jobPost.setSalaryMax(request.salaryMax());
        if (request.salaryCurrency() != null) jobPost.setSalaryCurrency(request.salaryCurrency());
        if (request.country() != null) jobPost.setCountry(normalizeCountry(request.country()));
        if (request.province() != null) jobPost.setProvince(request.province());
        if (request.description() != null) jobPost.setDescription(request.description());
        if (request.requirements() != null) jobPost.setRequirements(joinLines(request.requirements()));
        if (request.benefits() != null) jobPost.setBenefits(joinLines(request.benefits()));

        jobPostRepository.save(jobPost);
        return toDetail(jobPost);
    }

    @Override
    @Transactional
    public void publishJobPost(Integer id, Integer partnerId) {
        var jobPost = findOwnedJobPost(id, partnerId);
        jobPost.publish();
        jobPostRepository.save(jobPost);
    }

    @Override
    @Transactional
    public void closeJobPost(Integer id, Integer partnerId) {
        var jobPost = findOwnedJobPost(id, partnerId);
        jobPost.close();
        jobPostRepository.save(jobPost);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JobPostSummary> listJobPosts(Integer partnerId, Pageable pageable) {
        return jobPostRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId, pageable)
                .map(jp -> toSummary(jp, jobApplicationRepository.countByJobPostId(jp.getId())));
    }

    @Override
    @Transactional(readOnly = true)
    public JobPostDetail getJobPost(Integer id, Integer partnerId) {
        return toDetail(findOwnedJobPost(id, partnerId));
    }

    // ══════════════════════════════════════════════════════════
    //                    PUBLIC
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public Page<PublicJobSummary> searchPublicJobs(
            String country, String province, JobRoleKind roleKind,
            EmploymentType employmentType, String keyword, Pageable pageable) {
        Page<JobPost> page = jobPostRepository.findAll(
                publishedJobSpec(country, province, roleKind, employmentType, keyword),
                withDefaultSort(pageable));

        Map<Integer, String> centerNames = loadCenterNames(page.getContent());
        return page.map(jp -> toPublicSummary(jp, centerNames.get(jp.getPartnerId())));
    }

    /**
     * Filter chỉ được thêm khi có giá trị thật — xem WHY ở JobPostRepository:
     * bind một param null vào so sánh khiến PostgreSQL không suy được kiểu và
     * ném lỗi, nên cách duy nhất an toàn là KHÔNG bind nó.
     */
    private Specification<JobPost> publishedJobSpec(
            String country, String province, JobRoleKind roleKind,
            EmploymentType employmentType, String keyword) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), JobPostStatus.PUBLISHED));
            // Tin hết hạn không hiện; expiresAt null = không đặt hạn.
            predicates.add(cb.or(
                    cb.isNull(root.get("expiresAt")),
                    cb.greaterThan(root.get("expiresAt"), LocalDateTime.now())));

            // country là mã ISO 2 ký tự (chọn từ danh sách) → so khớp chính xác được.
            if (hasText(country)) predicates.add(cb.equal(root.get("country"), country));
            // province thì NGƯỢC LẠI: người tìm việc gõ tay ("TP.HCM", "Hồ Chí Minh",
            // "Ho Chi Minh"), còn trung tâm đăng tin gõ kiểu khác — so khớp chính xác
            // gần như luôn trượt và trông y hệt "không có việc nào".
            if (hasText(province)) {
                predicates.add(cb.like(cb.lower(root.get("province")),
                        "%" + province.trim().toLowerCase() + "%"));
            }
            if (roleKind != null) predicates.add(cb.equal(root.get("roleKind"), roleKind));
            if (employmentType != null) predicates.add(cb.equal(root.get("employmentType"), employmentType));
            if (hasText(keyword)) {
                predicates.add(cb.like(cb.lower(root.get("title")),
                        "%" + keyword.trim().toLowerCase() + "%"));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    /** Tin mới đăng lên trước — trước đây do ORDER BY trong @Query lo, giờ query đã bỏ. */
    private Pageable withDefaultSort(Pageable pageable) {
        if (pageable.getSort().isSorted()) return pageable;
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "publishedAt"));
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    /**
     * roleOther CHỈ có nghĩa khi roleKind = OTHER. Vai trò hệ thống thì ép null
     * để không bao giờ tồn tại tin mang nhãn tự do lẫn vai trò cố định.
     */
    private static String normalizeRoleOther(JobRoleKind roleKind, String roleOther) {
        if (roleKind != JobRoleKind.OTHER) return null;
        if (!hasText(roleOther)) {
            throw new BusinessException("Vui lòng nhập tên nhóm vai trò khi chọn \"Khác\".");
        }
        return roleOther.trim();
    }

    /**
     * Cột country là VARCHAR(2) (mã ISO). Gửi "Việt Nam" thì Postgres ném
     * "value too long for type character varying(2)" → client chỉ nhận 500 mù
     * (sự cố prod 2026-08-03). Chặn sớm ở đây để trả 400 kèm lý do đọc được.
     */
    private static String normalizeCountry(String country) {
        if (!hasText(country)) {
            throw new BusinessException("Vui lòng chọn quốc gia.");
        }
        String code = country.trim().toUpperCase();
        if (code.length() != 2) {
            throw new BusinessException(
                    "Quốc gia phải là mã 2 ký tự (VN, SG, TH, ID, MY, CN) — nhận được: \"" + country + "\".");
        }
        return code;
    }

    @Override
    @Transactional
    public PublicJobDetail getPublicJobBySlug(String slug) {
        var jobPost = jobPostRepository.findBySlugAndStatus(slug, JobPostStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));
        jobPost.incrementViewCount();
        jobPostRepository.save(jobPost);

        String centerName = partnerRepository.findById(jobPost.getPartnerId())
                .map(Partner::getName).orElse("");
        return toPublicDetail(jobPost, centerName);
    }

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════

    /** Mirror TeacherManagementServiceImpl.guardRecruitmentFeature — cùng 1 gate. */
    private void guardRecruitmentFeature(Integer partnerId) {
        quotaValidator.assertFeatureAllowed(PlanFeature.RECRUITMENT, partnerId);
    }

    JobPost findOwnedJobPost(Integer id, Integer partnerId) {
        return jobPostRepository.findByIdAndPartnerId(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));
    }

    private String generateUniqueSlug(String title) {
        String base = SlugGenerator.toSlug(title);
        String slug = base;
        int suffix = 2;
        while (jobPostRepository.existsBySlug(slug)) {
            slug = base + "-" + suffix++;
        }
        return slug;
    }

    private static String joinLines(List<String> lines) {
        if (lines == null || lines.isEmpty()) return null;
        return String.join("\n", lines.stream().filter(s -> s != null && !s.isBlank()).toList());
    }

    private static List<String> splitLines(String text) {
        if (text == null || text.isBlank()) return List.of();
        return List.of(text.split("\n"));
    }

    private Map<Integer, String> loadCenterNames(List<JobPost> jobPosts) {
        List<Integer> partnerIds = jobPosts.stream().map(JobPost::getPartnerId).distinct().toList();
        if (partnerIds.isEmpty()) return Map.of();
        return partnerRepository.findAllById(partnerIds).stream()
                .collect(java.util.stream.Collectors.toMap(Partner::getId, Function.identity()))
                .entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, e -> e.getValue().getName()));
    }

    private JobPostSummary toSummary(JobPost jp, long applicationCount) {
        return new JobPostSummary(
                jp.getId(), jp.getTitle(), jp.getSlug(), jp.getRoleKind(), jp.getRoleOther(), jp.getEmploymentType(),
                jp.getStatus(), jp.getSalaryMin(), jp.getSalaryMax(), jp.getSalaryCurrency(),
                jp.getCountry(), jp.getProvince(), applicationCount, jp.getViewCount(),
                jp.getPublishedAt(), jp.getCreatedAt());
    }

    private JobPostDetail toDetail(JobPost jp) {
        long applicationCount = jobApplicationRepository.countByJobPostId(jp.getId());
        return new JobPostDetail(
                jp.getId(), jp.getRoleKind(), jp.getRoleOther(), jp.getTitle(), jp.getSlug(), jp.getEmploymentType(),
                jp.getStatus(), jp.getSalaryMin(), jp.getSalaryMax(), jp.getSalaryCurrency(),
                jp.getCountry(), jp.getProvince(), jp.getDescription(),
                splitLines(jp.getRequirements()), splitLines(jp.getBenefits()),
                applicationCount, jp.getViewCount(), jp.getPublishedAt(), jp.getCreatedAt());
    }

    private PublicJobSummary toPublicSummary(JobPost jp, String centerName) {
        return new PublicJobSummary(
                jp.getSlug(), jp.getTitle(), centerName, jp.getRoleKind(), jp.getRoleOther(), jp.getEmploymentType(),
                jp.getSalaryMin(), jp.getSalaryMax(), jp.getSalaryCurrency(),
                jp.getCountry(), jp.getProvince(), jp.getPublishedAt());
    }

    private PublicJobDetail toPublicDetail(JobPost jp, String centerName) {
        return new PublicJobDetail(
                jp.getSlug(), jp.getTitle(), centerName, jp.getRoleKind(), jp.getRoleOther(), jp.getEmploymentType(),
                jp.getSalaryMin(), jp.getSalaryMax(), jp.getSalaryCurrency(),
                jp.getCountry(), jp.getProvince(), jp.getDescription(),
                splitLines(jp.getRequirements()), splitLines(jp.getBenefits()), jp.getPublishedAt());
    }
}
