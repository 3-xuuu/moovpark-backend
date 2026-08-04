package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.JobApplicationRequests.ApplyToJobRequest;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.HireResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.JobApplicationSummary;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.JobRoleKind;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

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
    private final PasswordEncoder passwordEncoder;
    private final PasswordGeneratorService passwordGenerator;
    private final FileService fileService;
    private final EmailService emailService;
    private final PlanQuotaValidator quotaValidator;

    // ══════════════════════════════════════════════════════════
    //                    PUBLIC — APPLY
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional
    public void apply(String jobPostSlug, ApplyToJobRequest request, MultipartFile cvFile) {
        var jobPost = jobPostRepository.findBySlugAndStatus(jobPostSlug, JobPostStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found or not published."));

        // Tin hết hạn VẪN hiện trên /jobs (gắn nhãn, không biến mất im lặng) nhưng
        // không nhận hồ sơ mới — center chưa kịp bấm Đóng tin không có nghĩa là còn
        // tuyển. Search public không lọc theo expiresAt nữa (xem publishedJobSpec).
        if (jobPost.getExpiresAt() != null && jobPost.getExpiresAt().isBefore(java.time.LocalDateTime.now())) {
            throw new BusinessException("This job posting is no longer accepting applications.");
        }

        var profile = findOrCreateTalentProfile(request);

        if (jobApplicationRepository.existsByJobPostIdAndTalentProfileId(jobPost.getId(), profile.getId())) {
            throw new BusinessException("You have already applied to this job post.");
        }

        if (cvFile != null && !cvFile.isEmpty()) {
            profile.setCvUrl(fileService.saveFile(cvFile, "job-applications"));
            talentProfileRepository.save(profile);
        }

        var application = JobApplication.builder()
                .jobPostId(jobPost.getId())
                .talentProfileId(profile.getId())
                .stage(ApplicationStage.NEW)
                .build();
        jobApplicationRepository.save(application);

        log.info("JobApplication created: jobPost={}, talentProfile={}", jobPost.getId(), profile.getId());
    }

    private TalentProfile findOrCreateTalentProfile(ApplyToJobRequest request) {
        var existing = talentProfileRepository.findByEmail(request.email());
        if (existing.isPresent()) {
            var profile = existing.get();
            profile.setFullName(request.fullName());
            profile.setPhone(request.phone());
            if (request.headline() != null) profile.setHeadline(request.headline());
            if (request.yearsExp() != null) profile.setYearsExp(request.yearsExp());
            if (request.bio() != null) profile.setBio(request.bio());
            if (request.videoUrl() != null) profile.setVideoUrl(request.videoUrl());
            if (request.country() != null) profile.setCountry(request.country());
            if (request.province() != null) profile.setProvince(request.province());
            return talentProfileRepository.save(profile);
        }
        var profile = TalentProfile.builder()
                .email(request.email())
                .fullName(request.fullName())
                .phone(request.phone())
                .headline(request.headline())
                .yearsExp(request.yearsExp())
                .bio(request.bio())
                .videoUrl(request.videoUrl())
                .country(request.country())
                .province(request.province())
                .openToWork(true)
                .build();
        return talentProfileRepository.save(profile);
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
    }

    @Override
    @Transactional
    public HireResult hire(Integer jobPostId, Integer applicationId, Integer partnerId,
                           JobRoleKind roleOverride, boolean callerIsOwner) {
        var jobPost = findOwnedJobPost(jobPostId, partnerId);
        var application = findApplication(jobPostId, applicationId);
        var profile = talentProfileRepository.findById(application.getTalentProfileId())
                .orElseThrow(() -> new ResourceNotFoundException("Talent profile not found."));

        JobRoleKind effectiveRole = resolveHireRole(jobPost.getRoleKind(), roleOverride);
        if (effectiveRole == JobRoleKind.ACCOUNTANT && !callerIsOwner) {
            throw new BusinessException(
                    "Chỉ chủ trường mới được cấp quyền Kế toán. Vui lòng nhờ chủ trường duyệt hồ sơ này.");
        }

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
                user = createUserForHire(profile, effectiveRole);
                profile.setConvertedUserId(user.getId());
                talentProfileRepository.save(profile);
                createdNewAccount = true;
            }
        }

        assignRole(user, profile, effectiveRole, partnerId);

        application.moveTo(ApplicationStage.HIRED);
        jobApplicationRepository.save(application);

        log.info("JobApplication hired: application={}, jobPost={}, user={}, roleKind={}",
                applicationId, jobPostId, user.getId(), effectiveRole);
        return new HireResult(applicationId, user.getId(), effectiveRole.name(), createdNewAccount);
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
    private User createUserForHire(TalentProfile profile, JobRoleKind roleKind) {
        String rawPassword = passwordGenerator.generate(16);
        var user = User.builder()
                .username(profile.getEmail())
                .email(profile.getEmail())
                .phoneNumber(profile.getPhone())
                .fullName(profile.getFullName())
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .roles(Set.of(mapToUserRole(roleKind)))
                .build();
        userRepository.save(user);

        // WHY gửi email SAU persist: đảm bảo user tồn tại trước khi gửi credential
        // (persist fail -> rollback -> không gửi email rác chứa credential vô nghĩa).
        emailService.sendNewAccountEmail(profile.getEmail(), profile.getEmail(), rawPassword, roleKind.name());
        return user;
    }

    /** Branch theo roleKind: TEACHER -> Teacher entity; còn lại -> Staff(role=StaffRole tương ứng). */
    private void assignRole(User user, TalentProfile profile, JobRoleKind roleKind, Integer partnerId) {
        // Tài khoản tạo mới đã mang sẵn role (createUserForHire), nhưng tài khoản
        // TÁI DÙNG thì chưa: lễ tân cũ trúng tuyển vị trí học vụ mà roles vẫn chỉ
        // có RECEPTION thì đăng nhập xong vẫn ra quyền lễ tân, không vào được
        // trang học vụ. Thêm role mới vào (giữ role cũ — họ có thể kiêm nhiệm).
        UserRole newRole = mapToUserRole(roleKind);
        if (!user.getRoles().contains(newRole)) {
            user.getRoles().add(newRole);
            userRepository.save(user);
        }

        if (roleKind == JobRoleKind.TEACHER) {
            quotaValidator.assertCanAdd(QuotaResource.TEACHER, partnerId);
            // Đã là Teacher (hire lần nữa vào tin GV khác của cùng center) — bỏ qua, tránh trùng.
            if (teacherRepository.findByUserId(user.getId()).isPresent()) return;
            var teacher = Teacher.builder()
                    .userId(user.getId())
                    .rootTenantId(partnerId)
                    .fullName(profile.getFullName())
                    .email(profile.getEmail())
                    .phoneNumber(profile.getPhone())
                    .areaOfExpertise(profile.getHeadline())
                    .yearsOfExperience(profile.getYearsExp() == null ? null : String.valueOf(profile.getYearsExp()))
                    .tellUs(profile.getBio())
                    .isActive(true)
                    .build();
            teacherRepository.save(teacher);
            return;
        }

        StaffRole staffRole = mapToStaffRole(roleKind);

        // Đã là nhân viên ở đây (ứng tuyển thêm vị trí khác) → ĐỔI vai trò trên bản
        // ghi cũ, tuyệt đối KHÔNG tạo dòng thứ hai: StaffRepository#findByUserId trả
        // Optional và được gọi ngay lúc đăng nhập (TokenClaimsBuilder), nên 2 Staff
        // active cùng userId sẽ ném NonUniqueResultException — người vừa trúng tuyển
        // mất luôn khả năng đăng nhập.
        var existingStaff = staffRepository.findByUserIdAndPartnerId(user.getId(), partnerId);
        if (existingStaff.isPresent()) {
            var staff = existingStaff.get();
            staff.setRole(staffRole);
            if (profile.getHeadline() != null) staff.setPosition(profile.getHeadline());
            staff.setActive(true);
            staffRepository.save(staff);
            return;
        }

        quotaValidator.assertCanAdd(QuotaResource.STAFF, partnerId);
        var staff = Staff.builder()
                .userId(user.getId())
                .partnerId(partnerId)
                .role(staffRole)
                .position(profile.getHeadline())
                .isActive(true)
                .build();
        staffRepository.save(staff);
    }

    /**
     * Tin OTHER (bảo vệ, tạp vụ...) không map được sang vai trò hệ thống nào,
     * nên người duyệt phải chọn lúc bấm Trúng tuyển. Tin có vai trò cố định thì
     * bỏ qua override — tránh việc đăng tin Giáo viên nhưng cấp nhầm quyền Kế toán.
     */
    private JobRoleKind resolveHireRole(JobRoleKind postRole, JobRoleKind roleOverride) {
        if (postRole != JobRoleKind.OTHER) return postRole;
        if (roleOverride == null || roleOverride == JobRoleKind.OTHER) {
            throw new BusinessException(
                    "Tin tuyển dụng thuộc nhóm \"Khác\" — hãy chọn vai trò hệ thống muốn cấp cho ứng viên.");
        }
        return roleOverride;
    }

    private UserRole mapToUserRole(JobRoleKind roleKind) {
        return switch (roleKind) {
            case TEACHER -> UserRole.TEACHER;
            case RECEPTION -> UserRole.RECEPTION;
            case ACADEMIC -> UserRole.ACADEMIC;
            case SALES -> UserRole.SALES;
            case ACCOUNTANT -> UserRole.ACCOUNTANT;
            case HR -> UserRole.HR;
            case GATE_SCANNER -> UserRole.GATE_SCANNER;
            // resolveHireRole() đã loại OTHER trước khi tới đây.
            case OTHER -> throw new IllegalStateException("OTHER must be resolved before mapping to UserRole.");
        };
    }

    private StaffRole mapToStaffRole(JobRoleKind roleKind) {
        return switch (roleKind) {
            case RECEPTION -> StaffRole.RECEPTION;
            case ACADEMIC -> StaffRole.ACADEMIC;
            case SALES -> StaffRole.SALES;
            case ACCOUNTANT -> StaffRole.ACCOUNTANT;
            case HR -> StaffRole.HR;
            case GATE_SCANNER -> StaffRole.GATE_SCANNER;
            case TEACHER -> throw new IllegalStateException("TEACHER handled separately, not a StaffRole.");
            case OTHER -> throw new IllegalStateException("OTHER must be resolved before mapping to StaffRole.");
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
                app.getNote(), app.getRating(), app.getCreatedAt(), app.getRespondedAt());
    }
}
