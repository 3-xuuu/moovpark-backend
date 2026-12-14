package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.GoogleIndexingService;
import com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter.RiskFlag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Hàng duyệt tin của admin hệ thống (docs/TALENT_PLAN.md Phase 1b, /admin/system/talent-moderation).
 * Duyệt: PENDING_REVIEW → PUBLISHED. Từ chối: PENDING_REVIEW hoặc PUBLISHED → REJECTED, kèm lý do và email báo tổ chức.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentModerationService {

    private final JobPostRepository jobPosts;
    private final PartnerRepository partners;
    private final GoogleIndexingService googleIndexingService;
    private final ApplicationEventPublisher events;

    @Value("${app.talent.url:https://talent.moovpark.com}")
    private String talentBaseUrl;

    /** Một dòng hàng duyệt: tin + cờ rủi ro + thông tin tổ chức để người duyệt quyết định không phải mở trang khác. */
    public record ModerationItem(
            Integer id, String title, String slug, JobPostStatus status,
            String description, String requirements, String benefits,
            Integer salaryMin, Integer salaryMax, String salaryCurrency, SalaryUnit salaryUnit,
            String country, String province,
            List<RiskFlag> riskFlags, String rejectionReason,
            LocalDateTime createdAt, LocalDateTime submittedAt, LocalDateTime reviewedAt,
            Org org) {}

    public record Org(Integer partnerId, String name, TenantKind tenantKind, TalentOrgType orgType,
                      String taxCode, boolean verified, String email, String phone) {}

    @Transactional(readOnly = true)
    public Page<ModerationItem> list(JobPostStatus status, Pageable pageable) {
        Page<JobPost> page = jobPosts.findByStatusOrderByUpdatedAtAsc(
                status == null ? JobPostStatus.PENDING_REVIEW : status, pageable);
        Map<Integer, Partner> orgs = partners.findAllById(page.getContent().stream()
                        .map(JobPost::getPartnerId).distinct().toList()).stream()
                .collect(Collectors.toMap(Partner::getId, Function.identity()));
        return page.map(jp -> toItem(jp, orgs.get(jp.getPartnerId())));
    }

    @Transactional
    public ModerationItem approve(Integer jobPostId, Integer reviewerUserId) {
        JobPost jobPost = find(jobPostId);
        if (jobPost.getStatus() != JobPostStatus.PENDING_REVIEW) {
            throw new BusinessException("TALENT_NOT_PENDING_REVIEW", "Only job posts waiting for review can be approved.");
        }
        jobPost.approve(reviewerUserId);
        jobPosts.save(jobPost);
        // Như publishJobPost: báo Google Indexing (fire-and-forget, no-op khi chưa cấu hình).
        googleIndexingService.notifyUrlUpdated(TalentUrls.jobUrl(talentBaseUrl, jobPost));
        log.info("JobPost approved: id={}, reviewer={}", jobPostId, reviewerUserId);
        return toItem(jobPost, partners.findById(jobPost.getPartnerId()).orElse(null));
    }

    @Transactional
    public ModerationItem reject(Integer jobPostId, String reason, Integer reviewerUserId) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("Please enter a rejection reason.");
        }
        JobPost jobPost = find(jobPostId);
        // PUBLISHED cũng gỡ được: tin MoovOS đăng thẳng nhưng bị bộ lọc gắn cờ ngầm.
        if (jobPost.getStatus() != JobPostStatus.PENDING_REVIEW && jobPost.getStatus() != JobPostStatus.PUBLISHED) {
            throw new BusinessException("TALENT_NOT_REVIEWABLE", "Only job posts in review or published can be rejected.");
        }
        boolean wasPublished = jobPost.getStatus() == JobPostStatus.PUBLISHED;
        jobPost.reject(reason.trim(), reviewerUserId);
        jobPosts.save(jobPost);
        if (wasPublished) googleIndexingService.notifyUrlDeleted(TalentUrls.jobUrl(talentBaseUrl, jobPost));
        events.publishEvent(new JobPostRejectedEvent(jobPost.getId()));
        log.info("JobPost rejected: id={}, reviewer={}", jobPostId, reviewerUserId);
        return toItem(jobPost, partners.findById(jobPost.getPartnerId()).orElse(null));
    }

    private JobPost find(Integer id) {
        return jobPosts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Job post not found."));
    }

    private static ModerationItem toItem(JobPost jp, Partner p) {
        Org org = p == null ? null : new Org(p.getId(), p.getName(), p.getTenantKind(), p.getOrgType(), p.getTaxCode(),
                p.getVerifiedAt() != null, p.getEmail(), p.getPhone());
        return new ModerationItem(jp.getId(), jp.getTitle(), jp.getSlug(), jp.getStatus(),
                jp.getDescription(), jp.getRequirements(), jp.getBenefits(),
                jp.getSalaryMin(), jp.getSalaryMax(), jp.getSalaryCurrency(), jp.getSalaryUnit(),
                jp.getCountry(), jp.getProvince(),
                JobPostRiskFilter.fromJson(jp.getRiskFlags()), jp.getRejectionReason(),
                jp.getCreatedAt(), jp.getUpdatedAt(), jp.getReviewedAt(), org);
    }
}
