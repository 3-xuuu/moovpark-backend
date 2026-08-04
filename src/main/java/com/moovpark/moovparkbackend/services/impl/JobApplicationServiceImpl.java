package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.BulkStageResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.HireResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.JobApplicationSummary;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.JobApplicationStageChangedEvent;
import com.moovpark.moovparkbackend.services.JobApplicationSubmittedEvent;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobApplicationServiceImpl implements JobApplicationService {

    private final JobApplicationRepository jobApplicationRepository;
    private final JobPostRepository jobPostRepository;
    private final TalentProfileRepository talentProfileRepository;
    private final UserRepository userRepository;
    private final TeacherRepository teacherRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final JobCategoryRepository jobCategoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordGeneratorService passwordGenerator;
    private final FileService fileService;
    private final EmailService emailService;
    private final PlanQuotaValidator quotaValidator;
    private final ApplicationEventPublisher eventPublisher;

    // ══════════════════════════════════════════════════════════
    //                    PUBLIC — APPLY
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional
    public void apply(String jobPostSlug, String talentEmail, MultipartFile cvFile) {
        var jobPost = jobPostRepository.findBySlugAndStatus(jobPostSlug, JobPostStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found or not published."));

        // Tin hết hạn VẪN hiện trên /jobs (gắn nhãn, không biến mất im lặng) nhưng
        // không nhận hồ sơ mới — center chưa kịp bấm Đóng tin không có nghĩa là còn
        // tuyển. Search public không lọc theo expiresAt nữa (xem publishedJobSpec).
        if (jobPost.getExpiresAt() != null && jobPost.getExpiresAt().isBefore(java.time.LocalDateTime.now())) {
            throw new BusinessException("This job posting is no longer accepting applications.");
        }

        var profile = talentProfileRepository.findByEmail(talentEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Talent profile not found."));

        // CV mới gửi kèm được ghi vào hồ sơ TRƯỚC khi chấm đủ/thiếu: ứng viên đã
        // có tên + SĐT chỉ thiếu CV thì nộp kèm CV ngay tại đây là hợp lệ, bắt họ
        // quay lại trang hồ sơ tải lên rồi mới cho nộp là thừa một vòng.
        if (cvFile != null && !cvFile.isEmpty()) {
            profile.setCvUrl(fileService.saveFile(cvFile, "job-applications"));
            talentProfileRepository.save(profile);
        }

        if (!profile.isComplete()) {
            throw new BusinessException(
                    "Vui lòng hoàn thiện hồ sơ (họ tên, số điện thoại và CV) trước khi ứng tuyển.");
        }

        if (jobApplicationRepository.existsByJobPostIdAndTalentProfileId(jobPost.getId(), profile.getId())) {
            throw new BusinessException("You have already applied to this job post.");
        }

        var application = JobApplication.builder()
                .jobPostId(jobPost.getId())
                .talentProfileId(profile.getId())
                .stage(ApplicationStage.NEW)
                .build();
        jobApplicationRepository.save(application);

        // AFTER_COMMIT (xem JobApplicationEmailListener) — báo center chủ tin qua email.
        eventPublisher.publishEvent(new JobApplicationSubmittedEvent(application.getId()));
        log.info("JobApplication created: jobPost={}, talentProfile={}", jobPost.getId(), profile.getId());
    }

    // ══════════════════════════════════════════════════════════
    //                    PARTNER ADMIN — KANBAN
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public Page<JobApplicationSummary> listApplications(Integer jobPostId, Integer partnerId, Pageable pageable) {
        findOwnedJobPost(jobPostId, partnerId);
        Page<JobApplication> applications = jobApplicationRepository.findByJobPostIdOrderByCreatedAtDesc(jobPostId, pageable);

        var profileIds = applications.getContent().stream().map(JobApplication::getTalentProfileId).distinct().toList();
        Map<Integer, TalentProfile> profilesById = profileIds.isEmpty() ? Map.of()
                : talentProfileRepository.findAllById(profileIds).stream()
                        .collect(java.util.stream.Collectors.toMap(TalentProfile::getId, p -> p));

        return applications.map(app -> toSummary(app, profilesById.get(app.getTalentProfileId())));
    }

    @Override
    @Transactional
    public void moveStage(Integer jobPostId, Integer applicationId, Integer partnerId, ApplicationStage stage, String note) {
        findOwnedJobPost(jobPostId, partnerId);
        var application = findApplication(jobPostId, applicationId);
        application.moveTo(stage);
        if (note != null) application.setNote(note);
        jobApplicationRepository.save(application);

        // AFTER_COMMIT (xem JobApplicationEmailListener) — báo candidate qua email.
        eventPublisher.publishEvent(new JobApplicationStageChangedEvent(applicationId, stage));
    }

    @Override
    @Transactional
    public BulkStageResult bulkMoveStage(Integer jobPostId, Integer partnerId, List<Integer> applicationIds, ApplicationStage stage) {
        findOwnedJobPost(jobPostId, partnerId);
        int moved = 0;
        int skipped = 0;
        for (Integer applicationId : applicationIds) {
            try {
                var application = findApplication(jobPostId, applicationId);
                application.moveTo(stage);
                jobApplicationRepository.save(application);
                // Mirror moveStage() — mỗi hồ sơ chuyển thật sự phải kích cùng
                // email candidate, bulk không phải đường tắt né thông báo.
                eventPublisher.publishEvent(new JobApplicationStageChangedEvent(applicationId, stage));
                moved++;
            } catch (BusinessException | ResourceNotFoundException e) {
                // Hồ sơ đã terminal (HIRED/REJECTED) hoặc không thuộc tin này —
                // bỏ qua từng dòng thay vì hỏng cả batch (rollback toàn bộ vì 1
                // hồ sơ lỗi sẽ rất khó chịu khi chọn 30 dòng cùng lúc).
                skipped++;
            }
        }
        return new BulkStageResult(moved, skipped);
    }

    @Override
    @Transactional
    public void markViewed(Integer jobPostId, Integer applicationId, Integer partnerId) {
        findOwnedJobPost(jobPostId, partnerId);
        var application = findApplication(jobPostId, applicationId);
        application.setViewedAt(java.time.LocalDateTime.now());
        jobApplicationRepository.save(application);
    }

    @Override
    @Transactional
    public HireResult hire(Integer jobPostId, Integer applicationId, Integer partnerId,
                           StaffRole staffRoleOverride, boolean callerIsOwner) {
        var jobPost = findOwnedJobPost(jobPostId, partnerId);
        var application = findApplication(jobPostId, applicationId);
        var profile = talentProfileRepository.findById(application.getTalentProfileId())
                .orElseThrow(() -> new ResourceNotFoundException("Talent profile not found."));

        if (jobPost.getJobCategoryId() == null) {
            throw new BusinessException(
                    "Tin tuyển dụng này chưa gán chức danh — vào Sửa tin để chọn chức danh trước khi tuyển.");
        }
        var category = jobCategoryRepository.findById(jobPost.getJobCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Job category not found."));

        // Category không cần tài khoản (Bảo mẫu/IT Support/Thủ kho/Tạp vụ/Bảo trì)
        // — KHÔNG tạo User, KHÔNG hỏi vai trò hệ thống (không có quyền nào để gán).
        // Mirror StaffServiceImpl.createStaff nhánh needsSystemAccount=false.
        if (!category.isNeedsSystemAccount()) {
            return hireWithoutAccount(application, profile, category, partnerId, applicationId, jobPostId);
        }

        boolean isTeacherHire = category.getTrack() == JobCategoryTrack.TEACHER;
        StaffRole effectiveStaffRole = isTeacherHire ? null : resolveEffectiveStaffRole(category, staffRoleOverride);
        if (effectiveStaffRole == StaffRole.ACCOUNTANT && !callerIsOwner) {
            throw new BusinessException(
                    "Chỉ chủ trường mới được cấp quyền Kế toán. Vui lòng nhờ chủ trường duyệt hồ sơ này.");
        }
        UserRole newUserRole = isTeacherHire ? UserRole.TEACHER : mapStaffRoleToUserRole(effectiveStaffRole);

        boolean createdNewAccount;
        User user;
        if (profile.getConvertedUserId() != null) {
            user = userRepository.findById(profile.getConvertedUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found."));
            createdNewAccount = false;
        } else {
            User existing = findExistingAccount(profile.getEmail());
            if (existing != null) {
                assertBelongsToTenant(existing, partnerId, profile.getEmail());
                // Người của chính trung tâm ứng tuyển thêm vị trí khác — dùng lại
                // tài khoản đang có, chỉ gắn thêm vai trò mới ở assignRole().
                user = existing;
                profile.setConvertedUserId(user.getId());
                talentProfileRepository.save(profile);
                createdNewAccount = false;
            } else {
                user = createUserForHire(profile, newUserRole);
                profile.setConvertedUserId(user.getId());
                talentProfileRepository.save(profile);
                createdNewAccount = true;
            }
        }

        assignRole(user, profile, category, effectiveStaffRole, newUserRole, partnerId);

        application.moveTo(ApplicationStage.HIRED);
        jobApplicationRepository.save(application);

        log.info("JobApplication hired: application={}, jobPost={}, user={}, category={}",
                applicationId, jobPostId, user.getId(), category.getCode());
        return new HireResult(applicationId, user.getId(), newUserRole.name(), createdNewAccount);
    }

    /**
     * Nhánh hire cho category needsSystemAccount=false — tạo Staff KHÔNG tài
     * khoản trực tiếp từ TalentProfile (danh tính lưu vào cột fallback, xem
     * Staff.java), không đụng User/UserRole. userId=null trong HireResult báo
     * FE biết đây không phải 1 tài khoản đăng nhập được.
     */
    private HireResult hireWithoutAccount(JobApplication application, TalentProfile profile, JobCategory category,
                                           Integer partnerId, Integer applicationId, Integer jobPostId) {
        quotaValidator.assertCanAdd(QuotaResource.STAFF, partnerId);
        var staff = Staff.builder()
                .partnerId(partnerId)
                .role(null)
                .position(profile.getHeadline())
                .jobCategoryId(category.getId())
                .fullNameFallback(profile.getFullName())
                .emailFallback(profile.getEmail())
                .phoneFallback(profile.getPhone())
                .isActive(true)
                .build();
        staffRepository.save(staff);

        application.moveTo(ApplicationStage.HIRED);
        jobApplicationRepository.save(application);

        // Nhánh này KHÔNG tạo tài khoản nên không có email credential nào khác báo
        // tin — gửi thẳng thư chúc mừng ở đây (mirror createUserForHire, cũng gửi
        // trong transaction vì sendEmail đã @Async, không chặn request).
        if (profile.getEmail() != null && !profile.getEmail().isBlank()) {
            String html = """
                    <h2>Congratulations!</h2>
                    <p>Hi %s,</p>
                    <p>You have been hired for the <b>%s</b> position. Welcome aboard!</p>
                    <p>The center will contact you directly with onboarding details.</p>
                    """.formatted(esc(profile.getFullName()), esc(category.getName()));
            emailService.sendEmail(profile.getEmail(), "You're hired — " + category.getName(), html);
        }

        log.info("JobApplication hired (no-account staff): application={}, jobPost={}, category={}",
                applicationId, jobPostId, category.getCode());
        return new HireResult(applicationId, null, category.getName(), false);
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════

    private JobPost findOwnedJobPost(Integer jobPostId, Integer partnerId) {
        return jobPostRepository.findByIdAndPartnerId(jobPostId, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));
    }

    private JobApplication findApplication(Integer jobPostId, Integer applicationId) {
        return jobApplicationRepository.findByIdAndJobPostId(applicationId, jobPostId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
    }

    /**
     * Tài khoản đã tồn tại mang email này, null nếu chưa có.
     *
     * <p>PHẢI tra CẢ username LẪN email: chỉ user do chính luồng hire sinh ra mới
     * có {@code username == email}. User tạo tay hoặc import Excel thường có
     * username riêng ("gv001") — chỉ kiểm username sẽ lọt, rồi vỡ ở ràng buộc
     * UNIQUE của cột email và trả 500 mù cho người đăng tin.</p>
     */
    private User findExistingAccount(String email) {
        return userRepository.findByEmail(email)
                .orElseGet(() -> userRepository.findByUsername(email).orElse(null));
    }

    /**
     * Chỉ cho tái dùng tài khoản khi người đó ĐÃ thuộc chính tenant đang tuyển
     * (Staff của center/zone con, hoặc Teacher trong pool của center).
     *
     * <p>WHY chặn phần còn lại: trùng email có thể là người của trung tâm khác,
     * là phụ huynh, hoặc đơn giản là gõ nhầm. Gắn bừa vào tài khoản đó = cấp
     * quyền vận hành tenant này cho người ngoài.</p>
     */
    private void assertBelongsToTenant(User existing, Integer partnerId, String email) {
        boolean isStaffHere = staffRepository.findByUserId(existing.getId())
                .filter(s -> belongsToScope(s.getPartnerId(), partnerId))
                .isPresent();
        boolean isTeacherHere = teacherRepository.findByUserId(existing.getId())
                .filter(t -> partnerId.equals(t.getRootTenantId()))
                .isPresent();

        if (!isStaffHere && !isTeacherHere) {
            throw new BusinessException(
                    ("Email \"%s\" đã có tài khoản trong hệ thống nhưng không thuộc trung tâm của bạn. "
                            + "Hãy đề nghị ứng viên dùng email khác, hoặc liên hệ quản trị viên MoovPark "
                            + "nếu đây đúng là người của trung tâm.").formatted(email));
        }
    }

    /** Staff có thể nằm ở chính root hoặc ở chi nhánh con — mirror StaffRepository root-scope. */
    private boolean belongsToScope(Integer staffPartnerId, Integer rootPartnerId) {
        if (staffPartnerId == null) return false;
        if (staffPartnerId.equals(rootPartnerId)) return true;
        return partnerRepository.findById(staffPartnerId)
                .map(p -> rootPartnerId.equals(p.getParentId()))
                .orElse(false);
    }

    /** Tạo User mới cho ứng viên trúng tuyển — mirror TeacherManagementServiceImpl.applyAsTeacher. */
    private User createUserForHire(TalentProfile profile, UserRole userRole) {
        String rawPassword = passwordGenerator.generate(16);
        var user = User.builder()
                .username(profile.getEmail())
                .email(profile.getEmail())
                .phoneNumber(profile.getPhone())
                .fullName(profile.getFullName())
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .roles(Set.of(userRole))
                .build();
        userRepository.save(user);

        // WHY gửi email SAU persist: đảm bảo user tồn tại trước khi gửi credential
        // (persist fail -> rollback -> không gửi email rác chứa credential vô nghĩa).
        emailService.sendNewAccountEmail(profile.getEmail(), profile.getEmail(), rawPassword, userRole.name());
        return user;
    }

    /** Branch theo category.track: TEACHER -> Teacher entity; STAFF -> Staff(role=effectiveStaffRole). */
    private void assignRole(User user, TalentProfile profile, JobCategory category,
                             StaffRole effectiveStaffRole, UserRole newUserRole, Integer partnerId) {
        // Tài khoản tạo mới đã mang sẵn role (createUserForHire), nhưng tài khoản
        // TÁI DÙNG thì chưa: lễ tân cũ trúng tuyển vị trí học vụ mà roles vẫn chỉ
        // có RECEPTION thì đăng nhập xong vẫn ra quyền lễ tân, không vào được
        // trang học vụ. Thêm role mới vào (giữ role cũ — họ có thể kiêm nhiệm).
        if (!user.getRoles().contains(newUserRole)) {
            user.getRoles().add(newUserRole);
            userRepository.save(user);
        }

        if (category.getTrack() == JobCategoryTrack.TEACHER) {
            quotaValidator.assertCanAdd(QuotaResource.TEACHER, partnerId);
            var existingTeacher = teacherRepository.findByUserId(user.getId());
            if (existingTeacher.isPresent()) {
                // Đã là Teacher (hire lần nữa vào tin GV khác của cùng center) —
                // cập nhật chức danh theo tin mới nhất, không tạo dòng thứ hai.
                var teacher = existingTeacher.get();
                teacher.setJobCategoryId(category.getId());
                teacherRepository.save(teacher);
                return;
            }
            var teacher = Teacher.builder()
                    .userId(user.getId())
                    .rootTenantId(partnerId)
                    .fullName(profile.getFullName())
                    .email(profile.getEmail())
                    .phoneNumber(profile.getPhone())
                    .areaOfExpertise(profile.getHeadline())
                    .yearsOfExperience(profile.getYearsExp() == null ? null : String.valueOf(profile.getYearsExp()))
                    .tellUs(profile.getBio())
                    .jobCategoryId(category.getId())
                    .isActive(true)
                    .build();
            teacherRepository.save(teacher);
            return;
        }

        // Đã là nhân viên ở đây (ứng tuyển thêm vị trí khác) → ĐỔI vai trò trên bản
        // ghi cũ, tuyệt đối KHÔNG tạo dòng thứ hai: StaffRepository#findByUserId trả
        // Optional và được gọi ngay lúc đăng nhập (TokenClaimsBuilder), nên 2 Staff
        // active cùng userId sẽ ném NonUniqueResultException — người vừa trúng tuyển
        // mất luôn khả năng đăng nhập.
        var existingStaff = staffRepository.findByUserIdAndPartnerId(user.getId(), partnerId);
        if (existingStaff.isPresent()) {
            var staff = existingStaff.get();
            staff.setRole(effectiveStaffRole);
            staff.setJobCategoryId(category.getId());
            if (profile.getHeadline() != null) staff.setPosition(profile.getHeadline());
            staff.setActive(true);
            staffRepository.save(staff);
            return;
        }

        quotaValidator.assertCanAdd(QuotaResource.STAFF, partnerId);
        var staff = Staff.builder()
                .userId(user.getId())
                .partnerId(partnerId)
                .role(effectiveStaffRole)
                .position(profile.getHeadline())
                .jobCategoryId(category.getId())
                .isActive(true)
                .build();
        staffRepository.save(staff);
    }

    /**
     * Category không có defaultStaffRole (Bảo mẫu/IT Support/Thủ kho/Tạp vụ/Bảo
     * trì — không role hệ thống nào khớp ngữ nghĩa) → người duyệt BẮT BUỘC chọn
     * tay lúc Hire, mirror hành vi cũ của JobRoleKind.OTHER.
     */
    private StaffRole resolveEffectiveStaffRole(JobCategory category, StaffRole staffRoleOverride) {
        if (category.getDefaultStaffRole() != null) return category.getDefaultStaffRole();
        if (staffRoleOverride == null) {
            throw new BusinessException(
                    ("Chức danh \"%s\" không có vai trò hệ thống mặc định — hãy chọn vai trò muốn cấp cho ứng viên.")
                            .formatted(category.getName()));
        }
        return staffRoleOverride;
    }

    private UserRole mapStaffRoleToUserRole(StaffRole staffRole) {
        return switch (staffRole) {
            case RECEPTION -> UserRole.RECEPTION;
            case ACADEMIC -> UserRole.ACADEMIC;
            case SALES -> UserRole.SALES;
            case ACCOUNTANT -> UserRole.ACCOUNTANT;
            case HR -> UserRole.HR;
            case GATE_SCANNER -> UserRole.GATE_SCANNER;
        };
    }

    private JobApplicationSummary toSummary(JobApplication app, TalentProfile profile) {
        return new JobApplicationSummary(
                app.getId(), app.getTalentProfileId(), app.getStage(),
                profile == null ? null : profile.getFullName(),
                profile == null ? null : profile.getEmail(),
                profile == null ? null : profile.getPhone(),
                profile == null ? null : profile.getHeadline(),
                profile == null ? null : profile.getYearsExp(),
                profile == null ? null : profile.getCvUrl(),
                profile == null ? null : profile.getVideoUrl(),
                app.getNote(), app.getRating(), app.getCreatedAt(), app.getRespondedAt(), app.getViewedAt());
    }
}
