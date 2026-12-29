package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.JobPostRequests.CreateJobPostRequest;
import com.moovpark.moovparkbackend.dto.request.JobPostRequests.TutoringJobFilter;
import com.moovpark.moovparkbackend.dto.request.JobPostRequests.UpdateJobPostRequest;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobCategoryRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.GoogleIndexingService;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import com.moovpark.moovparkbackend.services.talent.JobPostPublishValidator;
import com.moovpark.moovparkbackend.services.talent.JobPostMixedListing;
import com.moovpark.moovparkbackend.services.talent.TalentHomeSlotService;
import com.moovpark.moovparkbackend.services.talent.TalentRotation;
import com.moovpark.moovparkbackend.services.talent.TalentUrls;
import com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter;
import com.moovpark.moovparkbackend.services.talent.TalentJobTaxonomy;
import com.moovpark.moovparkbackend.models.enums.EducationReq;
import com.moovpark.moovparkbackend.models.enums.ExperienceReq;
import com.moovpark.moovparkbackend.models.enums.WorkMode;
import com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter.RiskFlag;
import com.moovpark.moovparkbackend.services.talent.TalentPosterAccess;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.utils.SlugGenerator;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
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
    private final JobCategoryRepository jobCategoryRepository;
    private final PlanQuotaValidator quotaValidator;
    private final GoogleIndexingService googleIndexingService;
    private final DelegationGuard delegationGuard;
    private final TalentPosterAccess posterAccess;
    private final com.moovpark.moovparkbackend.repositories.ClassRepository classRepository;
    private final TalentWalletService walletService;
    private final TalentWalletPolicy walletPolicy;
    private final TalentJobTaxonomy taxonomy;
    private final JobPostPublishValidator publishValidator;
    private final JobPostMixedListing mixedListing;
    private final TalentHomeSlotService homeSlots;

    /** Base URL trang ứng viên — build link JobPosting để báo Google Indexing API. */
    @Value("${app.talent.url:https://talent.moovpark.com}")
    private String talentBaseUrl;

    // ══════════════════════════════════════════════════════════
    //                    PARTNER ADMIN
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional
    public JobPostSummary createJobPost(CreateJobPostRequest request, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        guardRecruitmentFeature(partnerId);
        // Không chặn quota JOB_POST ở đây — trần 20/5 chỉ đếm tin PUBLISHED (xem
        // PlanQuotaValidator.currentUsage), soạn DRAFT thoải mái. Chặn thật ở
        // publishJobPost, đúng lúc tin sắp lên thành PUBLISHED.
        assertCategoryExists(request.jobCategoryId());
        TalentTutoringCodes.assertCoordinates(request.latitude(), request.longitude());
        assertExpiryWithinLimit(request.expiresOn());

        var jobPost = JobPost.builder()
                .partnerId(partnerId)
                .jobCategoryId(request.jobCategoryId())
                .title(request.title())
                .slug(generateUniqueSlug(request.title()))
                .employmentType(request.employmentType())
                .salaryMin(request.salaryMin())
                .salaryMax(request.salaryMax())
                .salaryCurrency(request.salaryCurrency())
                .country(normalizeCountry(request.country()))
                .province(request.province())
                .headcount(request.headcount())
                .workAddress(request.workAddress())
                .minYearsExp(request.minYearsExp())
                .workingHours(request.workingHours())
                .startsOn(request.startsOn())
                .contactName(request.contactName())
                .contactPhone(request.contactPhone())
                .expiresAt(endOfDay(request.expiresOn()))
                .description(request.description())
                .requirements(joinLines(request.requirements()))
                .benefits(joinLines(request.benefits()))
                .urgent(Boolean.TRUE.equals(request.urgent()))
                .salaryUnit(request.salaryUnit())
                .subjects(TalentTutoringCodes.subjects(request.subjects()))
                .gradeLevels(TalentTutoringCodes.gradeLevels(request.gradeLevels()))
                .latitude(request.latitude())
                .longitude(request.longitude())
                .online(Boolean.TRUE.equals(request.online()))
                .scheduleSlots(TalentTutoringCodes.scheduleSlots(request.scheduleSlots()))
                .classId(request.classId() == null ? null : assertClassOf(partnerId, request.classId()))
                .status(JobPostStatus.DRAFT)
                .viewCount(0)
                .jobLevel(request.jobLevel())
                .experienceReq(request.experienceReq() != null ? request.experienceReq() : experienceFromYears(request.minYearsExp()))
                .educationReq(request.educationReq() != null ? request.educationReq() : EducationReq.NONE)
                .certificateCodes(taxonomy.certificateCodes(request.certificateCodes()))
                .salaryNegotiable(Boolean.TRUE.equals(request.salaryNegotiable()))
                .wardCode(blankToNull(request.wardCode()))
                .build();
        applyWorkMode(jobPost, request.workMode(), request.online());
        applySalaryNegotiable(jobPost);
        jobPost.setProvinceCode(taxonomy.resolveProvinceCode(jobPost.getCountry(), request.provinceCode(), jobPost.getProvince()));
        if ((hasText(request.provinceCode()) || !hasText(jobPost.getProvince())) && jobPost.getProvinceCode() != null) {
            jobPost.setProvince(taxonomy.provinceName(jobPost.getCountry(), jobPost.getProvinceCode()));
        }
        jobPost.setFieldCodes(taxonomy.resolveFields(request.fieldCodes(), request.subjects()));
        if (jobPost.getLatitude() == null) {
            // Không chấm bản đồ = dạy tại trung tâm: lấy toạ độ trung tâm để tin vẫn lọc được theo khoảng cách.
            partnerRepository.findById(partnerId).ifPresent(p -> {
                jobPost.setLatitude(p.getLatitude());
                jobPost.setLongitude(p.getLongitude());
            });
        }
        refreshSearchText(jobPost);
        jobPostRepository.save(jobPost);

        log.info("JobPost created: id={}, partner={}, title={}", jobPost.getId(), partnerId, jobPost.getTitle());
        return toSummary(jobPost, 0);
    }

    @Override
    @Transactional
    public JobPostDetail updateJobPost(Integer id, UpdateJobPostRequest request, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        guardRecruitmentFeature(partnerId);
        var jobPost = findOwnedJobPost(id, partnerId);
        boolean lite = posterAccess.isLite(partnerId);
        String contentBefore = riskRelevantContent(jobPost);

        if (request.jobCategoryId() != null) {
            assertCategoryExists(request.jobCategoryId());
            jobPost.setJobCategoryId(request.jobCategoryId());
        }
        if (request.title() != null) jobPost.setTitle(request.title());
        if (request.employmentType() != null) jobPost.setEmploymentType(request.employmentType());
        if (request.salaryMin() != null) jobPost.setSalaryMin(request.salaryMin());
        if (request.salaryMax() != null) jobPost.setSalaryMax(request.salaryMax());
        if (request.salaryCurrency() != null) jobPost.setSalaryCurrency(request.salaryCurrency());
        if (request.country() != null) jobPost.setCountry(normalizeCountry(request.country()));
        if (request.province() != null) jobPost.setProvince(request.province());
        if (request.headcount() != null) jobPost.setHeadcount(request.headcount());
        if (request.workAddress() != null) jobPost.setWorkAddress(request.workAddress());
        if (request.minYearsExp() != null) jobPost.setMinYearsExp(request.minYearsExp());
        if (request.workingHours() != null) jobPost.setWorkingHours(request.workingHours());
        if (request.startsOn() != null) jobPost.setStartsOn(request.startsOn());
        if (request.contactName() != null) jobPost.setContactName(request.contactName());
        if (request.contactPhone() != null) jobPost.setContactPhone(request.contactPhone());
        if (request.expiresOn() != null) {
            assertExpiryWithinLimit(request.expiresOn());
            LocalDateTime newExpiry = endOfDay(request.expiresOn());
            // Gia hạn thì lần hết hạn kế được nhắc lại.
            if (!newExpiry.equals(jobPost.getExpiresAt())) jobPost.setExpiryRemindedAt(null);
            jobPost.setExpiresAt(newExpiry);
        }
        if (request.description() != null) jobPost.setDescription(request.description());
        if (request.urgent() != null) {
            // Bật "gấp" trên tin ĐANG PUBLISHED tính vào trần 5 ngay lập tức — tin
            // còn DRAFT thì tự do, trần chỉ áp dụng khi đang hiển thị công khai.
            boolean turningUrgentOn = request.urgent() && !jobPost.isUrgent();
            // Lite không có gói MoovOS nên không có trần "gấp" theo gói: có suất miễn phí riêng (D4), muốn nổi thêm thì Đẩy top.
            if (turningUrgentOn && jobPost.getStatus() == JobPostStatus.PUBLISHED && !lite) {
                quotaValidator.assertCanAdd(QuotaResource.JOB_POST_URGENT, partnerId);
            }
            if (turningUrgentOn && lite && jobPost.occupiesActiveSlot()) {
                // Cùng khoá tổ chức với submitJobPost: hai PATCH song song không cùng lọt qua phép đếm.
                partnerRepository.lockById(partnerId);
                assertLiteUrgentSlot(jobPost);
            }
            jobPost.setUrgent(request.urgent());
        }
        if (request.requirements() != null) jobPost.setRequirements(joinLines(request.requirements()));
        if (request.benefits() != null) jobPost.setBenefits(joinLines(request.benefits()));
        if (request.salaryUnit() != null) jobPost.setSalaryUnit(request.salaryUnit());
        if (request.subjects() != null) jobPost.setSubjects(TalentTutoringCodes.subjects(request.subjects()));
        if (request.gradeLevels() != null) jobPost.setGradeLevels(TalentTutoringCodes.gradeLevels(request.gradeLevels()));
        if (request.latitude() != null || request.longitude() != null) {
            TalentTutoringCodes.assertCoordinates(request.latitude(), request.longitude());
            jobPost.setLatitude(request.latitude());
            jobPost.setLongitude(request.longitude());
        }
        if (request.online() != null) jobPost.setOnline(request.online());
        if (request.scheduleSlots() != null) {
            jobPost.setScheduleSlots(TalentTutoringCodes.scheduleSlots(request.scheduleSlots()));
        }
        if (request.classId() != null) {
            jobPost.setClassId(request.classId() == 0 ? null : assertClassOf(jobPost.getPartnerId(), request.classId()));
        }
        applyFilterUpdates(jobPost, request);
        // Request chỉ kiểm min ≤ max khi gửi cả hai; sửa riêng một đầu thì so với đầu còn lại đang lưu.
        if (jobPost.getSalaryMin() != null && jobPost.getSalaryMax() != null && jobPost.getSalaryMin() > jobPost.getSalaryMax()) {
            throw new BusinessException("salaryMin must not be greater than salaryMax.");
        }

        // Lite sửa nội dung tin đang chạy / đang chờ duyệt: duyệt lại, không thì sau khi được duyệt sửa chèn SĐT, phí cọc
        // là lọt. Không tính lại hạn mức: tin này vốn đã chiếm một suất.
        if (lite && jobPost.occupiesActiveSlot() && !contentBefore.equals(riskRelevantContent(jobPost))) {
            reviewLite(jobPost, partnerRepository.findById(jobPost.getPartnerId()).orElseThrow());
        }

        refreshSearchText(jobPost);
        jobPostRepository.save(jobPost);
        return toDetail(jobPost);
    }

    /** Các trường lọc kiểu JobsGo của PATCH: null = giữ nguyên. */
    private void applyFilterUpdates(JobPost jobPost, UpdateJobPostRequest request) {
        if (request.jobLevel() != null) jobPost.setJobLevel(request.jobLevel());
        if (request.experienceReq() != null) jobPost.setExperienceReq(request.experienceReq());
        if (request.educationReq() != null) jobPost.setEducationReq(request.educationReq());
        if (request.certificateCodes() != null) jobPost.setCertificateCodes(taxonomy.certificateCodes(request.certificateCodes()));
        if (request.workMode() != null || request.online() != null) {
            applyWorkMode(jobPost, request.workMode(), request.online());
        }
        if (request.salaryNegotiable() != null) {
            jobPost.setSalaryNegotiable(request.salaryNegotiable());
        } else if (request.salaryMin() != null || request.salaryMax() != null) {
            // Form cũ không gửi cờ: gửi mức lương mới nghĩa là hết "thỏa thuận", không thì applySalaryNegotiable xoá luôn số vừa nhập.
            jobPost.setSalaryNegotiable(false);
        }
        applySalaryNegotiable(jobPost);
        if (request.wardCode() != null) jobPost.setWardCode(blankToNull(request.wardCode()));
        if (request.provinceCode() != null || request.province() != null || request.country() != null) {
            jobPost.setProvinceCode(taxonomy.resolveProvinceCode(jobPost.getCountry(), request.provinceCode(), jobPost.getProvince()));
            // Mã tỉnh chọn tường minh là nguồn đúng: chữ hiển thị phải theo mã, không giữ tên tỉnh cũ/đã gõ tay.
            boolean explicitCode = hasText(request.provinceCode());
            if ((explicitCode || !hasText(jobPost.getProvince())) && jobPost.getProvinceCode() != null) {
                jobPost.setProvince(taxonomy.provinceName(jobPost.getCountry(), jobPost.getProvinceCode()));
            }
        }
        if (request.fieldCodes() != null || request.subjects() != null) {
            jobPost.setFieldCodes(taxonomy.resolveFields(request.fieldCodes(),
                    request.fieldCodes() == null ? TalentTutoringCodes.split(jobPost.getSubjects()) : null));
        }
    }

    /**
     * workMode và cờ online cũ đồng bộ hai chiều: ONLINE ⇔ online=true. HYBRID/ONSITE để online=false (tin hybrid dạy ở trung tâm
     * một phần, bộ lọc "chỉ online" không nên bắt nó). Chỉ gửi online=true (form cũ) thì workMode = ONLINE.
     */
    private static void applyWorkMode(JobPost jobPost, WorkMode mode, Boolean online) {
        WorkMode resolved = mode != null ? mode
                : Boolean.TRUE.equals(online) ? WorkMode.ONLINE
                : Boolean.FALSE.equals(online) && jobPost.getWorkMode() == WorkMode.ONLINE ? WorkMode.ONSITE
                : jobPost.getWorkMode() == null ? WorkMode.ONSITE : jobPost.getWorkMode();
        jobPost.setWorkMode(resolved);
        jobPost.setOnline(resolved == WorkMode.ONLINE);
    }

    /** Không nhập min/max = thỏa thuận; tick thỏa thuận thì xoá min/max để không trưng số cũ. */
    private static void applySalaryNegotiable(JobPost jobPost) {
        if (jobPost.getSalaryMin() == null && jobPost.getSalaryMax() == null) jobPost.setSalaryNegotiable(true);
        if (jobPost.isSalaryNegotiable()) {
            jobPost.setSalaryMin(null);
            jobPost.setSalaryMax(null);
        }
    }

    private static ExperienceReq experienceFromYears(Integer years) {
        if (years == null || years <= 0) return ExperienceReq.NONE;
        if (years < 3) return ExperienceReq.Y1_3;
        if (years < 5) return ExperienceReq.Y3_5;
        return ExperienceReq.OVER_5;
    }

    private static String blankToNull(String s) {
        return hasText(s) ? s.trim() : null;
    }

    private void refreshSearchText(JobPost jobPost) {
        String centerName = partnerRepository.findById(jobPost.getPartnerId()).map(Partner::getName).orElse("");
        jobPost.setSearchText(taxonomy.searchText(jobPost, centerName));
    }

    @Override
    @Transactional
    public void publishJobPost(Integer id, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        guardRecruitmentFeature(partnerId);
        if (posterAccess.isLite(partnerId)) {
            // Lite không có đường đăng thẳng: luôn qua luật gửi duyệt + hạn mức.
            submitJobPost(id, partnerId);
            return;
        }
        var jobPost = findOwnedJobPost(id, partnerId);
        // Đã PUBLISHED rồi (vd bấm đăng 2 lần) thì bỏ qua check quota — tin này
        // đã nằm trong current usage, assertCanAdd sẽ tính nó 2 lần và tự chặn oan.
        if (jobPost.getStatus() != JobPostStatus.PUBLISHED) {
            publishValidator.assertComplete(jobPost);
            quotaValidator.assertCanAdd(QuotaResource.JOB_POST, partnerId);
            if (jobPost.isUrgent()) {
                quotaValidator.assertCanAdd(QuotaResource.JOB_POST_URGENT, partnerId);
            }
        }
        // Tin MoovOS vẫn hiện ngay; bộ lọc chạy ngầm, cờ lưu lại để admin rà (TALENT_PLAN "Duyệt tin lai").
        scanRisk(jobPost);
        jobPost.publish();
        jobPostRepository.save(jobPost);
        // Fire-and-forget (xem GoogleIndexingServiceImpl) — không chặn response
        // nếu Google API chậm/lỗi, và no-op an toàn nếu chưa cấu hình credentials.
        googleIndexingService.notifyUrlUpdated(TalentUrls.jobUrl(talentBaseUrl, jobPost));
    }

    // Có @Transactional riêng (không dùng default method của interface): default method gọi trên proxy sẽ chạy trên target thô,
    // bỏ qua transaction của overload ba tham số.
    @Override
    @Transactional
    public JobPostDetail submitJobPost(Integer id, Integer partnerId) {
        return submitJobPost(id, partnerId, false);
    }

    @Override
    @Transactional
    public JobPostDetail submitJobPost(Integer id, Integer partnerId, boolean confirmCharge) {
        // Khoá dòng tổ chức: hai lần gửi đồng thời không cùng lọt qua phép đếm hạn mức.
        Partner org = partnerRepository.lockById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
        if (!posterAccess.usesLiteRules(org)) {
            throw new BusinessException("Only Talent Lite organisations submit job posts for review. Use publish instead.");
        }
        var jobPost = findOwnedJobPost(id, partnerId);
        // Bấm gửi 2 lần: tin đã chạy / đã chờ duyệt thì giữ nguyên, không đếm hạn mức lần nữa.
        if (jobPost.occupiesActiveSlot()) return toDetail(jobPost);
        publishValidator.assertComplete(jobPost);
        if (jobPost.isUrgent()) assertLiteUrgentSlot(jobPost);

        long active = jobPostRepository.countByPartnerIdAndStatusIn(partnerId, ACTIVE_SLOT_STATUSES);
        if (active >= LITE_FREE_ACTIVE_POSTS) {
            chargeExtraLitePost(org, jobPost, confirmCharge);
        }
        reviewLite(jobPost, org);
        jobPostRepository.save(jobPost);
        log.info("Lite JobPost submitted: id={}, partner={}, status={}", jobPost.getId(), partnerId, jobPost.getStatus());
        return toDetail(jobPost);
    }

    /** Trạng thái chiếm một suất "tin đang chạy" của Lite (xem JobPost#occupiesActiveSlot). */
    private static final List<JobPostStatus> ACTIVE_SLOT_STATUSES =
            List.of(JobPostStatus.PUBLISHED, JobPostStatus.PENDING_REVIEW);

    /** Bộ lọc so trùng mô tả với các tin đã gửi trong khoảng này. */
    private static final int DUPLICATE_WINDOW_DAYS = 30;

    /** Khoá idempotency của khoản trả cho tin thêm: mỗi tin chỉ trả một lần, sửa / gửi lại không trả nữa. */
    private static String extraPostKey(JobPost jobPost) {
        return "extra-post:" + jobPost.getId();
    }

    /**
     * Quá {@link #LITE_FREE_ACTIVE_POSTS} tin đang chạy thì tin thêm trả {@code 50 Credits}, một lần cho mỗi tin.
     *
     * <ul>
     *   <li>Tin đã trả rồi (đóng / bị từ chối / sửa rồi gửi lại): đi tiếp, không trừ, không hỏi lại. Tin đã đóng cũng KHÔNG được hoàn.</li>
     *   <li>Ví tắt (cờ pháp lý): giữ nguyên {@link #LITE_FREE_QUOTA_REACHED}, Lite chỉ có suất miễn phí.</li>
     *   <li>Chưa {@code confirmCharge}: {@link #LITE_EXTRA_POST_CONFIRM} kèm giá, để client hỏi người dùng rồi gửi lại.</li>
     *   <li>Đã xác nhận: trừ ví; thiếu Credits thì {@code TALENT_WALLET_INSUFFICIENT}. Trừ chung transaction với việc gửi tin nên
     *       gửi lỗi thì khoản trừ cũng rollback.</li>
     * </ul>
     */
    private void chargeExtraLitePost(Partner org, JobPost jobPost, boolean confirmCharge) {
        String key = extraPostKey(jobPost);
        if (walletService.isCharged(key)) return;
        if (!walletPolicy.isEnabled()) {
            throw new BusinessException(LITE_FREE_QUOTA_REACHED,
                    "You already have " + LITE_FREE_ACTIVE_POSTS + " active job posts (published or in review). "
                            + "Close one before submitting another.");
        }
        long price = walletPolicy.priceExtraPostCredits();
        if (!confirmCharge) {
            throw new BusinessException(LITE_EXTRA_POST_CONFIRM,
                    "You already have " + LITE_FREE_ACTIVE_POSTS + " active job posts. Submitting another costs " + price
                            + " Moov Points; confirm to continue.", Map.of("credits", price));
        }
        walletService.charge(org.getId(), TalentWalletEntryType.EXTRA_POST, price, key);
    }

    /** Lite chỉ có {@link #LITE_FREE_URGENT_POSTS} tin Gấp đang chạy cùng lúc; tin Gấp cũ (trước D4) được giữ nguyên. */
    private void assertLiteUrgentSlot(JobPost jobPost) {
        Integer selfId = jobPost.getId() == null ? -1 : jobPost.getId();
        long others = jobPostRepository.countActiveUrgent(
                jobPost.getPartnerId(), ACTIVE_SLOT_STATUSES, selfId, LocalDateTime.now());
        if (others >= LITE_FREE_URGENT_POSTS) {
            throw new BusinessException(LITE_URGENT_LIMIT, "You already have " + LITE_FREE_URGENT_POSTS
                    + " urgent job post running. Boost a post to make it stand out, or turn urgent off on the other one.");
        }
    }

    /** Hạn tin đặt tay không được xa quá {@link JobPost#MAX_LIFETIME_DAYS} ngày kể từ hôm nay. */
    private static void assertExpiryWithinLimit(LocalDate expiresOn) {
        if (expiresOn != null && expiresOn.isAfter(LocalDate.now().plusDays(JobPost.MAX_LIFETIME_DAYS))) {
            throw new BusinessException(EXPIRY_TOO_FAR,
                    "A job post can run at most " + JobPost.MAX_LIFETIME_DAYS + " days. Pick an earlier expiry date, then extend it later.");
        }
    }

    @Override
    @Transactional
    public JobPostDetail boostJobPost(Integer id, Integer partnerId) {
        // Cùng thứ tự khoá với submitJobPost (tổ chức rồi ví) để hai thao tác song song không khoá chéo nhau.
        Partner org = partnerRepository.lockById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
        // D5: tổ chức MoovOS (có add-on Talent) cũng mua Đẩy top bằng Credits, cùng giá với Lite.
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        guardRecruitmentFeature(partnerId);
        var jobPost = findOwnedJobPost(id, partnerId);
        if (jobPost.getStatus() != JobPostStatus.PUBLISHED) {
            throw new BusinessException(BOOST_NOT_PUBLISHED, "Only published job posts can be boosted.");
        }
        LocalDateTime now = LocalDateTime.now();
        // Không bán Đẩy top cho tin sắp hết hạn (chặn trước khi trừ tiền): trả 100 Credits cho tin biến mất ngày mai là oan.
        if (jobPost.getExpiresAt() != null
                && jobPost.getExpiresAt().isBefore(now.plusHours(BOOST_MIN_REMAINING_HOURS))) {
            throw new BusinessException(BOOST_EXPIRING,
                    "This job post expires within " + BOOST_MIN_REMAINING_HOURS + " hours. Extend its expiry date before boosting.");
        }
        // Suất trang chủ đã gồm Đẩy top: mua thêm chỉ tốn Credits oan.
        if (homeSlots.hasActiveSlot(jobPost.getId())) {
            throw new BusinessException(BOOST_HAS_HOME_SLOT, "This job post already has a homepage slot, which includes boosting.");
        }
        // Một khoản trả cho mỗi tin mỗi ngày: bấm hai lần (double-click, client thử lại) không trừ hai lần, cũng không cộng hai lần.
        // Đẩy lại ở ngày khác khi đang đẩy dở thì trả thêm và cộng nối 7 ngày.
        String key = "boost:" + jobPost.getId() + ":" + now.toLocalDate();
        if (walletService.isCharged(key)) return toDetail(jobPost);
        walletService.charge(org.resolveTenantRootId(), TalentWalletEntryType.BOOST, walletPolicy.priceBoost7dCredits(), key);
        jobPost.applyPaidBoost(BOOST_DAYS, now);
        jobPostRepository.save(jobPost);
        log.info("JobPost boosted: id={}, partner={}, until={}", jobPost.getId(), partnerId, jobPost.getFeaturedUntil());
        return toDetail(jobPost);
    }

    @Override
    @Transactional
    public JobPostDetail bumpJobPost(Integer id, Integer partnerId) {
        Partner org = partnerRepository.lockById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        guardRecruitmentFeature(partnerId);
        var jobPost = findOwnedJobPost(id, partnerId);
        LocalDateTime now = LocalDateTime.now();
        if (jobPost.getStatus() != JobPostStatus.PUBLISHED || jobPost.isExpiredAt(now)) {
            throw new BusinessException(BOOST_NOT_PUBLISHED, "Only live published job posts can be bumped.");
        }
        // Tin đang đẩy / có suất trang chủ đã xếp trên tin tự nhiên: làm mới chỉ tốn Credits oan.
        if (jobPost.isBoostedAt(now) || homeSlots.hasActiveSlot(jobPost.getId())) {
            throw new BusinessException(BUMP_NOT_NEEDED, "This job post is already boosted, so refreshing it would not change its position.");
        }
        // 24 giờ kể từ lần làm mới (hoặc đăng) gần nhất; khoá sổ chỉ chặn bấm đúp.
        String key = "bump:" + jobPost.getId() + ":" + now.toLocalDate();
        if (walletService.isCharged(key) || (jobPost.getBumpedAt() != null && jobPost.getBumpedAt().isAfter(now.minusDays(1)))) {
            throw new BusinessException(BUMP_ALREADY_TODAY, "This job post was refreshed or published within the last 24 hours. Try again later.");
        }
        walletService.charge(org.resolveTenantRootId(), TalentWalletEntryType.BUMP, walletPolicy.priceBumpCredits(), key);
        jobPost.setBumpedAt(now);
        jobPostRepository.save(jobPost);
        log.info("JobPost bumped: id={}, partner={}", jobPost.getId(), partnerId);
        return toDetail(jobPost);
    }

    /**
     * Luật duyệt Lite: quét rủi ro; đơn vị đã xác minh + tin sạch thì đăng ngay, còn lại vào hàng duyệt.
     */
    private void reviewLite(JobPost jobPost, Partner org) {
        List<RiskFlag> flags = scanRisk(jobPost);
        jobPost.submitForReview();
        if (org.getVerifiedAt() != null && flags.isEmpty()) {
            jobPost.publish();
            googleIndexingService.notifyUrlUpdated(TalentUrls.jobUrl(talentBaseUrl, jobPost));
        }
    }

    /** Chạy bộ lọc rủi ro, lưu cờ + content hash lên tin; trả danh sách cờ. */
    private List<RiskFlag> scanRisk(JobPost jobPost) {
        List<RiskFlag> flags = new ArrayList<>(JobPostRiskFilter.scan(new JobPostRiskFilter.Content(
                jobPost.getTitle(), jobPost.getDescription(), jobPost.getRequirements(), jobPost.getBenefits(),
                jobPost.getSalaryMin(), jobPost.getSalaryMax(), jobPost.getSalaryUnit(), jobPost.getSalaryCurrency())));
        String hash = JobPostRiskFilter.contentHash(jobPost.getDescription());
        jobPost.setContentHash(hash);
        // Tin chưa lưu (id null) không xảy ra ở đây — luôn gọi trên tin đã có; -1 cho chắc khi so "id khác".
        Integer selfId = jobPost.getId() == null ? -1 : jobPost.getId();
        if (hash != null && jobPostRepository.existsDuplicateContent(hash, selfId,
                List.of(JobPostStatus.PUBLISHED, JobPostStatus.PENDING_REVIEW, JobPostStatus.REJECTED),
                LocalDateTime.now().minusDays(DUPLICATE_WINDOW_DAYS))) {
            flags.add(JobPostRiskFilter.duplicateFlag());
        }
        jobPost.setRiskFlags(JobPostRiskFilter.toJson(flags));
        return flags;
    }

    /** Các trường bộ lọc rủi ro đọc — đổi một trong số này trên tin Lite đang chạy thì phải duyệt lại. */
    private static String riskRelevantContent(JobPost jp) {
        return String.join("\n|\n", String.valueOf(jp.getTitle()), String.valueOf(jp.getDescription()),
                String.valueOf(jp.getRequirements()), String.valueOf(jp.getBenefits()),
                String.valueOf(jp.getSalaryMin()), String.valueOf(jp.getSalaryMax()),
                String.valueOf(jp.getSalaryUnit()), String.valueOf(jp.getSalaryCurrency()));
    }

    @Override
    @Transactional
    public void closeJobPost(Integer id, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        var jobPost = findOwnedJobPost(id, partnerId);
        boolean wasPublished = jobPost.getStatus() == JobPostStatus.PUBLISHED;
        jobPost.close();
        jobPostRepository.save(jobPost);
        // Tin đã lên Google for Jobs mà đóng thì báo gỡ (no-op khi chưa cấu hình).
        if (wasPublished) googleIndexingService.notifyUrlDeleted(TalentUrls.jobUrl(talentBaseUrl, jobPost));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JobPostSummary> listJobPosts(Integer partnerId, Pageable pageable) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        Page<JobPost> page = jobPostRepository.findVisibleToCaller(partnerId, pageable);

        // 1 query GROUP BY cho CẢ trang thay vì countByJobPostId từng dòng
        // (25 tin = 26 query trước đây). Tin không có hồ sơ nào không xuất
        // hiện trong kết quả GROUP BY — default 0/0 khi map.get() miss.
        List<Integer> ids = page.getContent().stream().map(JobPost::getId).toList();
        Map<Integer, long[]> countsById = ids.isEmpty() ? Map.of()
                : jobApplicationRepository.countsByJobPostIds(ids, ApplicationStage.NEW).stream()
                        .collect(java.util.stream.Collectors.toMap(
                                row -> (Integer) row[0],
                                row -> new long[]{((Number) row[1]).longValue(),
                                        row[2] == null ? 0L : ((Number) row[2]).longValue()}));

        return page.map(jp -> {
            long[] counts = countsById.getOrDefault(jp.getId(), new long[]{0L, 0L});
            return toSummary(jp, counts[0], counts[1]);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public JobPostDetail getJobPost(Integer id, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        return toDetail(findOwnedJobPost(id, partnerId));
    }

    // ══════════════════════════════════════════════════════════
    //                    PUBLIC
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public Page<PublicJobSummary> searchPublicJobs(
            String country, String province, String groupCode, String categorySlug,
            EmploymentType employmentType, String keyword, Integer salaryMin, String salaryCurrency,
            TutoringJobFilter tutoring, boolean activeOnly, Pageable pageable) {
        TutoringJobFilter filter = normalizedFilter(tutoring);
        Specification<JobPost> spec = publicSpec(country, province, groupCode, categorySlug, employmentType, keyword,
                salaryMin, salaryCurrency, filter);
        if (activeOnly) spec = spec.and(notExpiredSpec());
        // Client gửi sort riêng thì theo sort đó. Không thì tin đang đẩy xếp đầu: lọc theo vị trí thì tutoringSpec orderBy
        // (đẩy trước, rồi gần nhất), còn lại thì boostedFirstSpec orderBy (đẩy trước, mới nhất trước).
        boolean userSorted = pageable.getSort().isSorted();
        Page<JobPost> page;
        if (!filter.hasLocation() && !userSorted && JobPostMixedListing.boostedPerPage(pageable.getPageSize()) > 0) {
            // Mặc định: trộn tin đẩy như quảng cáo, xoay theo khung 10 phút (P1-4). Trang quá nhỏ thì dùng thứ tự cũ bên dưới.
            page = mixedListing.page(spec, pageable);
        } else {
            if (!filter.hasLocation() && !userSorted) spec = spec.and(boostedFirstSpec());
            Pageable paging = userSorted ? pageable : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
            page = jobPostRepository.findAll(spec, paging);
        }

        Map<Integer, Partner> centers = loadCenters(page.getContent());
        return page.map(jp -> toPublicSummary(jp, centers.get(jp.getPartnerId()), distanceFrom(filter, jp)));
    }


    @Override
    @Transactional(readOnly = true)
    public com.moovpark.moovparkbackend.dto.response.JobPostResponses.HomeJobs getHomeJobs(int featuredSlots, int latestSlots) {
        LocalDateTime now = LocalDateTime.now();
        TutoringJobFilter none = normalizedFilter(null);
        Specification<JobPost> active = publicSpec(null, null, null, null, null, null, null, null, none).and(notExpiredSpec());

        // Khối nổi bật = tin đang chiếm suất "Lên trang chủ" (tối đa 24, D1), thứ tự xoay theo khung 10 phút. Tin chỉ Đẩy top
        // không lên trang chủ mà ở /jobs.
        List<Integer> slotIds = homeSlots.activeJobPostIds();
        List<JobPost> featured = featuredSlots == 0 || slotIds.isEmpty() ? List.of() : TalentRotation.pick(
                jobPostRepository.findAll(active.and((root, query, cb) -> root.get("id").in(slotIds))),
                JobPost::getId, JobPost::getPartnerId, TalentRotation.seed(java.time.Clock.systemDefaultZone()),
                featuredSlots, featuredSlots);
        // Khối mới chỉ loại những tin đã hiện ở khối nổi bật; tin có suất mà chưa lọt vòng xoay vẫn có chỗ ở đây.
        List<Integer> shownIds = featured.stream().map(JobPost::getId).toList();
        Specification<JobPost> notShown = shownIds.isEmpty() ? active
                : active.and((root, query, cb) -> cb.not(root.get("id").in(shownIds)));
        Specification<JobPost> newest = notShown.and((root, query, cb) -> {
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(JobPostMixedListing.newestFirst(cb, root));
            }
            return cb.conjunction();
        });
        List<JobPost> latest = latestSlots == 0 ? List.of()
                : jobPostRepository.findAll(newest, PageRequest.of(0, latestSlots)).getContent();

        List<JobPost> all = new ArrayList<>(featured);
        all.addAll(latest);
        Map<Integer, Partner> centers = loadCenters(all);
        return new com.moovpark.moovparkbackend.dto.response.JobPostResponses.HomeJobs(
                featured.stream().map(jp -> toPublicSummary(jp, centers.get(jp.getPartnerId()), null)).toList(),
                latest.stream().map(jp -> toPublicSummary(jp, centers.get(jp.getPartnerId()), null)).toList());
    }

    private static TutoringJobFilter normalizedFilter(TutoringJobFilter tutoring) {
        TutoringJobFilter filter = tutoring == null
                ? new TutoringJobFilter(null, null, null, null, null, null) : tutoring;
        if (filter.hasLocation()) TalentTutoringCodes.assertCoordinates(filter.latitude(), filter.longitude());
        return filter;
    }

    /** Bộ lọc dùng chung của tìm kiếm công khai và cảnh báo việc mới: đã đăng, trung tâm còn add-on Talent, khớp mọi tham số. */
    private Specification<JobPost> publicSpec(
            String country, String province, String groupCode, String categorySlug,
            EmploymentType employmentType, String keyword, Integer salaryMin, String salaryCurrency,
            TutoringJobFilter filter) {
        // Resolve groupCode/categorySlug -> tập job_category_id TRƯỚC khi vào
        // Specification — job_categories không phải @ManyToOne relation trên
        // JobPost (chỉ lưu id trần, xem WHY ở JobPost.jobCategoryId), nên lọc
        // theo group/category phải qua subquery id thay vì join trực tiếp.
        // categorySlug (trang facet SEO /jobs/category/{slug}) CHÍNH XÁC hơn
        // groupCode (chip lọc cả khối) — ưu tiên categorySlug nếu cả 2 cùng gửi.
        List<Integer> categoryIds;
        if (hasText(categorySlug)) {
            categoryIds = jobCategoryRepository.findBySlug(categorySlug)
                    .map(c -> List.of(c.getId()))
                    .orElse(List.of()); // slug lạ → không tin nào khớp, không phải "bỏ qua filter"
        } else if (hasText(groupCode)) {
            categoryIds = jobCategoryRepository.findByIsActiveTrueOrderByGroupCodeAscSortOrderAsc().stream()
                    .filter(c -> c.getGroupCode().equals(groupCode))
                    .map(c -> c.getId())
                    .toList();
        } else {
            categoryIds = null;
        }

        return publishedJobSpec(country, province, categoryIds, employmentType, keyword, salaryMin, salaryCurrency)
                .and(tutoringSpec(filter))
                .and(entitledPosterSpec(posterAccess.publicPosterRootIds()));
    }

    @Override
    @Transactional(readOnly = true)
    public NewJobMatches findNewPublicJobs(
            String country, String province, String groupCode, EmploymentType employmentType, String keyword,
            TutoringJobFilter tutoring, LocalDateTime since, int maxTitles) {
        LocalDateTime now = LocalDateTime.now();
        Specification<JobPost> spec = publicSpec(country, province, groupCode, null, employmentType, keyword, null, null,
                normalizedFilter(tutoring))
                .and((root, query, cb) -> cb.and(
                        cb.greaterThan(root.<LocalDateTime>get("publishedAt"), since),
                        cb.or(cb.isNull(root.get("expiresAt")), cb.greaterThan(root.<LocalDateTime>get("expiresAt"), now))));
        Page<JobPost> page = jobPostRepository.findAll(spec,
                PageRequest.of(0, maxTitles, Sort.by(Sort.Direction.DESC, "publishedAt")));
        return new NewJobMatches(page.getTotalElements(), page.getContent().stream().map(JobPost::getTitle).toList());
    }

    /** Chưa hết hạn (không có hạn thì coi là còn). */
    private static Specification<JobPost> notExpiredSpec() {
        return (root, query, cb) -> cb.or(cb.isNull(root.get("expiresAt")),
                cb.greaterThan(root.<LocalDateTime>get("expiresAt"), LocalDateTime.now()));
    }

    /**
     * Chỉ tin của trung tâm (hoặc chi nhánh của trung tâm) còn add-on Talent. Add-on hết hạn thì tin biến khỏi trang công khai
     * thay vì để ứng viên bấm ứng tuyển rồi nhận câu upsell viết cho trung tâm (TALENT_PLAN B14). Lọc trong SQL để phân trang đúng.
     */
    private static Specification<JobPost> entitledPosterSpec(java.util.Set<Integer> entitledRoots) {
        return (root, query, cb) -> {
            if (entitledRoots.isEmpty()) return cb.disjunction();
            var branches = query.subquery(Integer.class);
            var branch = branches.from(Partner.class);
            branches.select(branch.get("id")).where(branch.get("parentId").in(entitledRoots));
            return cb.or(root.get("partnerId").in(entitledRoots), root.get("partnerId").in(branches));
        };
    }

    /** Tin công khai chỉ hiện khi đơn vị đăng tin còn add-on Talent, hoặc là tổ chức Lite (xem entitledPosterSpec). */
    private boolean posterEntitled(JobPost jobPost) {
        return posterAccess.canRecruit(jobPost.getPartnerId());
    }

    /** Bán kính mặc định và trần khi lọc theo vị trí, km. Trần để không biến lọc thành "cả nước". */
    private static final int DEFAULT_SEARCH_RADIUS_KM = 10;
    private static final int MAX_SEARCH_RADIUS_KM = 100;

    private Specification<JobPost> tutoringSpec(TutoringJobFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (hasText(filter.subject())) {
                predicates.add(TalentTutoringCodes.containsCode(cb, root.get("subjects"), TalentTutoringCodes.subjects(List.of(filter.subject()))));
            }
            if (hasText(filter.gradeLevel())) {
                predicates.add(TalentTutoringCodes.containsCode(cb, root.get("gradeLevels"), TalentTutoringCodes.gradeLevels(List.of(filter.gradeLevel()))));
            }
            if (Boolean.TRUE.equals(filter.online())) {
                predicates.add(cb.isTrue(root.get("online")));
            }
            if (filter.hasLocation()) {
                int radius = filter.radiusKm() == null ? DEFAULT_SEARCH_RADIUS_KM
                        : Math.max(1, Math.min(MAX_SEARCH_RADIUS_KM, filter.radiusKm()));
                Expression<Double> distance = distanceKm(cb, root.get("latitude"), root.get("longitude"),
                        filter.latitude(), filter.longitude());
                // Lớp online không phụ thuộc khoảng cách nên luôn lọt qua.
                predicates.add(cb.or(cb.isTrue(root.get("online")),
                        cb.and(cb.isNotNull(root.get("latitude")), cb.le(distance, (double) radius))));
                // Count query của Spring Data bỏ orderBy, nên chỉ áp ở query lấy dữ liệu.
                if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                    query.orderBy(boostRank(cb, root), cb.asc(cb.coalesce(distance, Double.MAX_VALUE)), JobPostMixedListing.newestFirst(cb, root));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    /** Haversine trong SQL (Postgres có sẵn radians/sin/cos/asin/sqrt), km. Cùng công thức TalentTutoringCodes#distanceKm. */
    private static Expression<Double> distanceKm(CriteriaBuilder cb, Expression<Double> lat, Expression<Double> lng,
                                                 double originLat, double originLng) {
        Expression<Double> latRad = cb.function("radians", Double.class, lat);
        Expression<Double> originLatRad = cb.literal(Math.toRadians(originLat));
        Expression<Double> halfDLat = cb.quot(cb.diff(latRad, originLatRad), 2.0).as(Double.class);
        Expression<Double> halfDLng = cb.quot(
                cb.diff(cb.function("radians", Double.class, lng), cb.literal(Math.toRadians(originLng))), 2.0).as(Double.class);
        Expression<Double> sinLat = cb.function("sin", Double.class, halfDLat);
        Expression<Double> sinLng = cb.function("sin", Double.class, halfDLng);
        Expression<Double> a = cb.sum(
                cb.prod(sinLat, sinLat),
                cb.prod(cb.prod(cb.literal(Math.cos(Math.toRadians(originLat))), cb.function("cos", Double.class, latRad)),
                        cb.prod(sinLng, sinLng)));
        Expression<Double> c = cb.function("asin", Double.class,
                cb.function("least", Double.class, cb.literal(1.0), cb.sqrt(a).as(Double.class)));
        return cb.prod(cb.literal(2 * 6371.0), c);
    }

    private static Double distanceFrom(TutoringJobFilter filter, JobPost jp) {
        if (!filter.hasLocation() || jp.getLatitude() == null) return null;
        double km = TalentTutoringCodes.distanceKm(filter.latitude(), filter.longitude(), jp.getLatitude(), jp.getLongitude());
        return Math.round(km * 10) / 10.0;
    }

    /**
     * Filter chỉ được thêm khi có giá trị thật — xem WHY ở JobPostRepository:
     * bind một param null vào so sánh khiến PostgreSQL không suy được kiểu và
     * ném lỗi, nên cách duy nhất an toàn là KHÔNG bind nó.
     */
    private Specification<JobPost> publishedJobSpec(
            String country, String province, List<Integer> categoryIds,
            EmploymentType employmentType, String keyword, Integer salaryMin, String salaryCurrency) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), JobPostStatus.PUBLISHED));
            // Tin hết hạn VẪN hiện (gắn nhãn "Hết hạn" ở FE, chặn ứng tuyển ở
            // JobApplicationServiceImpl#apply) — trung tâm chưa đóng tin thủ công
            // thì ứng viên vẫn nên thấy nó từng tồn tại, không biến mất im lặng.

            // country là mã ISO 2 ký tự (chọn từ danh sách) → so khớp chính xác được.
            if (hasText(country)) predicates.add(cb.equal(root.get("country"), country));
            // province thì NGƯỢC LẠI: người tìm việc gõ tay ("TP.HCM", "Hồ Chí Minh",
            // "Ho Chi Minh"), còn trung tâm đăng tin gõ kiểu khác — so khớp chính xác
            // gần như luôn trượt và trông y hệt "không có việc nào".
            if (hasText(province)) {
                predicates.add(cb.like(cb.lower(root.get("province")),
                        "%" + province.trim().toLowerCase() + "%"));
            }
            // categoryIds == null → không lọc (chưa chọn khối). categoryIds rỗng
            // (groupCode lạ, không khớp category nào) → ép false, không trả bừa cả list.
            if (categoryIds != null) {
                predicates.add(categoryIds.isEmpty()
                        ? cb.disjunction()
                        : root.get("jobCategoryId").in(categoryIds));
            }
            if (employmentType != null) predicates.add(cb.equal(root.get("employmentType"), employmentType));
            if (hasText(keyword)) {
                predicates.add(cb.like(cb.lower(root.get("title")),
                        "%" + keyword.trim().toLowerCase() + "%"));
            }
            // "Từ X" — job đạt ngưỡng nếu salaryMax >= X, hoặc (không có salaryMax
            // nhưng salaryMin >= X).
            //
            // WHY thêm currency match: trước đây so số thô bất kể tiền tệ — tin
            // "4000 SGD" (~76tr VNĐ) bị loại khỏi preset "Từ 5.000.000" vì
            // 4000 < 5000000. FE giờ gửi kèm salaryCurrency theo country đang chọn
            // (xem CURRENCY_BY_COUNTRY ở TalentJobsClient), nên lọc đúng thị trường.
            //
            // WHY "VND" khớp CẢ tin salaryCurrency null: model cũ không bắt buộc
            // currency, phần lớn tin VN cũ để trống ngầm hiểu là VNĐ — coi null là
            // VND để không làm biến mất tin cũ khi filter mặc định VN chạy.
            if (salaryMin != null && hasText(salaryCurrency)) {
                String cur = salaryCurrency.trim().toUpperCase();
                Predicate currencyMatch = "VND".equals(cur)
                        ? cb.or(cb.isNull(root.get("salaryCurrency")), cb.equal(cb.upper(root.get("salaryCurrency")), cur))
                        : cb.equal(cb.upper(root.get("salaryCurrency")), cur);
                predicates.add(cb.and(currencyMatch, cb.or(
                        cb.greaterThanOrEqualTo(root.get("salaryMax"), salaryMin),
                        cb.and(cb.isNull(root.get("salaryMax")), cb.greaterThanOrEqualTo(root.get("salaryMin"), salaryMin))
                )));
            } else if (salaryMin != null) {
                // Fallback (không currency đi kèm) — mirror hành vi cũ, so số thô.
                predicates.add(cb.or(
                        cb.greaterThanOrEqualTo(root.get("salaryMax"), salaryMin),
                        cb.and(cb.isNull(root.get("salaryMax")), cb.greaterThanOrEqualTo(root.get("salaryMin"), salaryMin))
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    /**
     * Thứ tự mặc định của danh sách công khai: tin đang đẩy (featuredUntil > bây giờ) trước, rồi mới đăng hoặc mới làm mới nhất.
     * Tin Gấp chỉ có nhãn, không được xếp trên (quyết định 25/12/2026: Gấp miễn phí không được đè tin trả phí làm mới). WHY orderBy trong Specification chứ không phải Sort của Pageable: Sort chỉ
     * sắp theo thuộc tính, không biểu diễn được "featuredUntil > now". Count query của Spring Data bỏ orderBy nên chỉ áp ở query
     * lấy dữ liệu.
     */
    private static Specification<JobPost> boostedFirstSpec() {
        return (root, query, cb) -> {
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(boostRank(cb, root), JobPostMixedListing.newestFirst(cb, root));
            }
            return cb.conjunction();
        };
    }

    /** 1 nếu tin đang được đẩy và chưa hết hạn, 0 nếu không; xếp giảm dần để tin đẩy lên đầu. */
    private static jakarta.persistence.criteria.Order boostRank(CriteriaBuilder cb, jakarta.persistence.criteria.Root<JobPost> root) {
        LocalDateTime now = LocalDateTime.now();
        Expression<Integer> boosted = cb.<Integer>selectCase()
                .when(cb.and(cb.greaterThan(root.<LocalDateTime>get("featuredUntil"), now),
                        cb.or(cb.isNull(root.get("expiresAt")), cb.greaterThan(root.<LocalDateTime>get("expiresAt"), now))), 1)
                .otherwise(0);
        return cb.desc(boosted);
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    /** Hạn nộp là 1 NGÀY (form chỉ hỏi ngày), lưu tới 23:59:59 để còn hiệu lực suốt ngày đó. */
    private static LocalDateTime endOfDay(LocalDate date) {
        return date == null ? null : date.atTime(23, 59, 59);
    }

    private static boolean isExpired(JobPost jp) {
        return jp.getExpiresAt() != null && jp.getExpiresAt().isBefore(LocalDateTime.now());
    }

    /** Lớp phải thuộc trung tâm đăng tin hoặc một chi nhánh của trung tâm đó. */
    private Integer assertClassOf(Integer jobPartnerId, Integer classId) {
        var clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        Integer classPartnerId = clazz.getPartnerId();
        boolean sameTree = classPartnerId == jobPartnerId.intValue()
                || partnerRepository.findById(classPartnerId).map(p -> jobPartnerId.equals(p.getParentId())).orElse(false);
        if (!sameTree) throw new ResourceNotFoundException("Class not found.");
        return classId;
    }

    private void assertCategoryExists(Integer jobCategoryId) {
        if (!jobCategoryRepository.existsById(jobCategoryId)) {
            throw new ResourceNotFoundException("Job category not found: " + jobCategoryId);
        }
    }

    /**
     * Cột country là VARCHAR(2) (mã ISO). Gửi "Việt Nam" thì Postgres ném
     * "value too long for type character varying(2)" → client chỉ nhận 500 mù
     * (sự cố prod 2026-08-03). Chặn sớm ở đây để trả 400 kèm lý do đọc được.
     */
    private static String normalizeCountry(String country) {
        if (!hasText(country)) {
            throw new BusinessException("Please select a country.");
        }
        String code = country.trim().toUpperCase();
        if (code.length() != 2) {
            throw new BusinessException(
                    "Country must be a 2-letter ISO 3166-1 code (e.g. VN, US, GB, JP) — received: \"" + country + "\".");
        }
        return code;
    }

    @Override
    @Transactional
    public PublicJobDetail getPublicJobBySlug(String slug) {
        var jobPost = jobPostRepository.findBySlugAndStatus(slug, JobPostStatus.PUBLISHED)
                .filter(this::posterEntitled)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));
        jobPost.incrementViewCount();
        jobPostRepository.save(jobPost);

        Partner center = partnerRepository.findById(jobPost.getPartnerId()).orElse(null);
        return toPublicDetail(jobPost, center);
    }

    @Override
    @Transactional
    public PublicJobDetail getPublicJobById(Integer id) {
        var jobPost = jobPostRepository.findById(id)
                .filter(jp -> jp.getStatus() == JobPostStatus.PUBLISHED)
                .filter(this::posterEntitled)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));
        jobPost.incrementViewCount();
        jobPostRepository.save(jobPost);
        Partner center = partnerRepository.findById(jobPost.getPartnerId()).orElse(null);
        return toPublicDetail(jobPost, center);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PublicJobSummary> getPublicSummariesByIds(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        Map<Integer, JobPost> byId = jobPostRepository.findAllById(ids).stream()
                .collect(java.util.stream.Collectors.toMap(JobPost::getId, Function.identity()));
        Map<Integer, Partner> centers = loadCenters(new ArrayList<>(byId.values()));
        return ids.stream().map(byId::get)
                .filter(java.util.Objects::nonNull)
                .map(jp -> toPublicSummary(jp, centers.get(jp.getPartnerId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PublicJobSummary> getJobsAtSameCenter(String slug, int limit) {
        var jobPost = jobPostRepository.findBySlug(slug).orElse(null);
        // Tin không tồn tại/đã bị xoá → trả rỗng thay vì 404: khối này chỉ là gợi ý
        // phụ ở cuối trang, không đáng làm vỡ cả trang chi tiết đang xem dở.
        if (jobPost == null || !posterEntitled(jobPost)) return List.of();

        Partner center = partnerRepository.findById(jobPost.getPartnerId()).orElse(null);
        Page<JobPost> page = jobPostRepository.findByPartnerIdAndStatusAndSlugNot(
                jobPost.getPartnerId(), JobPostStatus.PUBLISHED, slug,
                PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "publishedAt")));

        return page.getContent().stream().map(jp -> toPublicSummary(jp, center)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeaturedEmployer> getFeaturedEmployers(int limit) {
        // Kho ứng viên = các đơn vị nhiều tin nhất (tối đa FEATURED_EMPLOYER_POOL); từ đó xoay theo khung 10 phút (D2, P1-7) để
        // đơn vị ngoài top vẫn có lúc được hiện, đơn vị đã xác minh xếp trước đơn vị chưa xác minh.
        var counts = jobPostRepository.findPartnerJobCounts(JobPostStatus.PUBLISHED, PageRequest.of(0, FEATURED_EMPLOYER_POOL));
        if (counts.isEmpty()) return List.of();

        Map<Integer, Partner> partners = partnerRepository
                .findAllById(counts.stream().map(JobPostRepository.PartnerJobCount::getPartnerId).toList())
                .stream()
                .collect(java.util.stream.Collectors.toMap(Partner::getId, Function.identity()));

        record Candidate(Integer partnerId, FeaturedEmployer employer) {}
        List<Candidate> verified = new ArrayList<>();
        List<Candidate> unverified = new ArrayList<>();
        for (var c : counts) {
            Partner p = partners.get(c.getPartnerId());
            // Partner bị xoá giữa lúc đếm và load (hiếm) — bỏ qua thay vì NPE.
            if (p == null) continue;
            // Add-on Talent hết hạn: tin đã ẩn khỏi trang công khai, logo cũng không hiện.
            if (!posterAccess.canRecruit(p)) continue;
            boolean moovOs = usesMoovOs(p);
            // Thứ tự ưu tiên giữ như cũ (đã xác minh hoặc khách MoovOS lên trước); chỉ nhãn tách làm hai.
            boolean ok = isVerifiedEmployer(p) || moovOs;
            FeaturedEmployer fe = new FeaturedEmployer(p.getName(), p.getAvatarUrl(), c.getJobCount(), isVerifiedEmployer(p), moovOs);
            (ok ? verified : unverified).add(new Candidate(p.getId(), fe));
        }
        long seed = TalentRotation.seed(java.time.Clock.systemDefaultZone());
        int slots = Math.max(1, limit);
        // Chỉ đơn vị chưa xác minh khi đơn vị đã xác minh không lấp đủ số ô: ưu tiên xác minh là chủ ý (P1-7).
        List<Candidate> picked = new ArrayList<>(TalentRotation.pick(verified, Candidate::partnerId, Candidate::partnerId, seed, slots, 1));
        if (picked.size() < slots) {
            picked.addAll(TalentRotation.pick(unverified, Candidate::partnerId, Candidate::partnerId, seed, slots - picked.size(), 1));
        }
        return picked.stream().map(Candidate::employer).toList();
    }

    /** Số đơn vị nhiều tin nhất đưa vào vòng xoay "Nhà tuyển dụng nổi bật". */
    private static final int FEATURED_EMPLOYER_POOL = 100;

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════

    /** Mirror TeacherManagementServiceImpl.guardRecruitmentFeature — cùng 1 gate. Lite không cần add-on (TalentPosterAccess). */
    private void guardRecruitmentFeature(Integer partnerId) {
        posterAccess.assertCanRecruit(partnerId);
    }

    JobPost findOwnedJobPost(Integer id, Integer partnerId) {
        return jobPostRepository.findOwnedOrChildJobPost(id, partnerId)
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

    /** Giữ nguyên Partner (không rút riêng tên) vì listing còn cần logo để vẽ avatar. */
    private Map<Integer, Partner> loadCenters(List<JobPost> jobPosts) {
        List<Integer> partnerIds = jobPosts.stream().map(JobPost::getPartnerId).distinct().toList();
        if (partnerIds.isEmpty()) return Map.of();
        return partnerRepository.findAllById(partnerIds).stream()
                .collect(java.util.stream.Collectors.toMap(Partner::getId, Function.identity()));
    }

    private JobPostSummary toSummary(JobPost jp, long applicationCount) {
        return toSummary(jp, applicationCount, 0);
    }

    private JobPostSummary toSummary(JobPost jp, long applicationCount, long newApplicationCount) {
        return new JobPostSummary(
                jp.getId(), jp.getTitle(), jp.getSlug(), jp.getJobCategoryId(), jp.getEmploymentType(),
                jp.getStatus(), jp.isUrgent(), jp.getSalaryMin(), jp.getSalaryMax(), jp.getSalaryCurrency(),
                jp.getCountry(), jp.getProvince(), applicationCount, newApplicationCount, jp.getViewCount(),
                jp.getPublishedAt(), jp.getCreatedAt(), jp.getSalaryUnit(), jp.getRejectionReason(), jp.getFeaturedUntil());
    }

    private JobPostDetail toDetail(JobPost jp) {
        long applicationCount = jobApplicationRepository.countByJobPostId(jp.getId());
        LocalDate expiresOn = jp.getExpiresAt() == null ? null : jp.getExpiresAt().toLocalDate();
        return new JobPostDetail(
                jp.getId(), jp.getJobCategoryId(), jp.getTitle(), jp.getSlug(), jp.getEmploymentType(),
                jp.getStatus(), jp.isUrgent(), jp.getSalaryMin(), jp.getSalaryMax(), jp.getSalaryCurrency(),
                jp.getCountry(), jp.getProvince(),
                jp.getHeadcount(), jp.getWorkAddress(), jp.getMinYearsExp(), jp.getWorkingHours(),
                jp.getStartsOn(), jp.getContactName(), jp.getContactPhone(), expiresOn,
                jp.getDescription(), splitLines(jp.getRequirements()), splitLines(jp.getBenefits()),
                applicationCount, jp.getViewCount(), jp.getPublishedAt(), jp.getCreatedAt(),
                jp.getSalaryUnit(), TalentTutoringCodes.split(jp.getSubjects()), TalentTutoringCodes.split(jp.getGradeLevels()),
                jp.getLatitude(), jp.getLongitude(), jp.isOnline(), TalentTutoringCodes.split(jp.getScheduleSlots()),
                jp.getClassId(),
                jp.getClassId() == null ? null : classRepository.findById(jp.getClassId()).map(c -> c.getClassName()).orElse(null),
                JobPostRiskFilter.fromJson(jp.getRiskFlags()), jp.getRejectionReason(), jp.getReviewedAt(), jp.getFeaturedUntil(),
                jp.getJobLevel(), jp.getExperienceReq(), jp.getEducationReq(), List.of(jp.getCertificateCodes()),
                jp.getWorkMode(), jp.isSalaryNegotiable(), jp.getProvinceCode(), jp.getWardCode(), List.of(jp.getFieldCodes()));
    }

    private PublicJobSummary toPublicSummary(JobPost jp, Partner center) {
        return toPublicSummary(jp, center, null);
    }

    /**
     * Toạ độ trả ra API công khai làm tròn ~1 km: lớp 1-1 có thể dạy tại nhà học sinh, ghim chính xác
     * sẽ lộ địa chỉ nhà. Khoảng cách vẫn tính trên toạ độ gốc ở server.
     */
    private PublicJobSummary toPublicSummary(JobPost jp, Partner center, Double distanceKm) {
        String centerName = center != null ? center.getName() : "";
        String centerLogoUrl = center != null ? center.getAvatarUrl() : null;
        return new PublicJobSummary(
                jp.getSlug(), jp.getTitle(), centerName, centerLogoUrl,
                jp.getJobCategoryId(), jp.getEmploymentType(), jp.isUrgent(),
                jp.getSalaryMin(), jp.getSalaryMax(), jp.getSalaryCurrency(),
                jp.getCountry(), jp.getProvince(), jp.getPublishedAt(), isExpired(jp),
                jp.getSalaryUnit(), TalentTutoringCodes.split(jp.getSubjects()), TalentTutoringCodes.split(jp.getGradeLevels()),
                TalentTutoringCodes.roundCoordinate(jp.getLatitude()), TalentTutoringCodes.roundCoordinate(jp.getLongitude()),
                jp.isOnline(), distanceKm,
                jp.getId(), center == null ? null : center.getId(), TalentUrls.centerSlug(center), center != null && isVerifiedEmployer(center),
                jp.getCreatedAt(),
                jp.getJobLevel(), jp.getExperienceReq(), jp.getEducationReq(), List.of(jp.getCertificateCodes()),
                jp.getWorkMode(), jp.isSalaryNegotiable(), jp.getProvinceCode(), jp.getWardCode(), List.of(jp.getFieldCodes()),
                jp.isBoostedAt(LocalDateTime.now()), center != null && usesMoovOs(center), jp.refreshedAt());
    }

    private PublicJobDetail toPublicDetail(JobPost jp, Partner center) {
        String centerName = center != null ? center.getName() : "";
        String centerLogoUrl = center != null ? center.getAvatarUrl() : null;
        String centerIntroduction = center != null ? center.getIntroduction() : null;
        String centerAddress = center != null ? center.getAddress() : null;
        // Chưa đặt địa chỉ làm việc riêng → mặc định làm việc tại địa chỉ trung tâm.
        String workAddress = hasText(jp.getWorkAddress()) ? jp.getWorkAddress() : centerAddress;
        LocalDate expiresOn = jp.getExpiresAt() == null ? null : jp.getExpiresAt().toLocalDate();

        return new PublicJobDetail(
                jp.getSlug(), jp.getTitle(), centerName, centerLogoUrl, centerIntroduction,
                centerAddress,
                jp.getJobCategoryId(), jp.getEmploymentType(), jp.isUrgent(),
                jp.getSalaryMin(), jp.getSalaryMax(), jp.getSalaryCurrency(),
                jp.getCountry(), jp.getProvince(),
                jp.getHeadcount(), workAddress, jp.getMinYearsExp(), jp.getWorkingHours(),
                jp.getStartsOn(), jp.getContactName(), expiresOn,
                daysRemaining(jp), isExpired(jp),
                jp.getDescription(), splitLines(jp.getRequirements()), splitLines(jp.getBenefits()),
                jp.getPublishedAt(),
                jp.getSalaryUnit(), TalentTutoringCodes.split(jp.getSubjects()), TalentTutoringCodes.split(jp.getGradeLevels()),
                TalentTutoringCodes.roundCoordinate(jp.getLatitude()), TalentTutoringCodes.roundCoordinate(jp.getLongitude()),
                jp.isOnline(), TalentTutoringCodes.split(jp.getScheduleSlots()),
                center != null && isVerifiedEmployer(center),
                jp.getId(), center == null ? null : center.getId(), TalentUrls.centerSlug(center), jp.getCreatedAt(),
                jp.getJobLevel(), jp.getExperienceReq(), jp.getEducationReq(), List.of(jp.getCertificateCodes()),
                jp.getWorkMode(), jp.isSalaryNegotiable(), jp.getProvinceCode(), jp.getWardCode(), List.of(jp.getFieldCodes()),
                center != null && usesMoovOs(center), jp.refreshedAt(), jp.isBoostedAt(LocalDateTime.now()));
    }

    /** Huy hiệu "Đã xác minh": chỉ khi admin đã duyệt giấy phép. Là khách MoovOS chưa đủ (quyết định 22/12/2026). */
    private boolean isVerifiedEmployer(Partner center) {
        return center.getVerifiedAt() != null;
    }

    /** Nhãn "Dùng MoovOS": khách trả phí của hệ thống, không nói gì về giấy phép. */
    private boolean usesMoovOs(Partner center) {
        return !posterAccess.usesLiteRules(center);
    }

    /**
     * Số ngày còn lại tới hạn nộp hồ sơ. Tính ở server để mọi ứng viên thấy cùng
     * một con số bất kể máy họ đặt múi giờ nào. Âm (đã quá hạn) kẹp về 0 —
     * "còn -3 ngày" vô nghĩa, phía FE đã có nhãn Hết hạn riêng.
     */
    private static Integer daysRemaining(JobPost jp) {
        if (jp.getExpiresAt() == null) return null;
        long days = java.time.temporal.ChronoUnit.DAYS.between(
                LocalDate.now(), jp.getExpiresAt().toLocalDate());
        return (int) Math.max(0, days);
    }
}
