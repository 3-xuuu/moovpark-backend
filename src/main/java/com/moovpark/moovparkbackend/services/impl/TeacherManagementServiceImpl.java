package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.CreateTeacherRequest;
import com.moovpark.moovparkbackend.dto.request.PublicTeacherApplyRequest;
import com.moovpark.moovparkbackend.dto.request.UpdateTeacherRequest;
import com.moovpark.moovparkbackend.dto.response.TeacherManagementResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.AssignmentStatus;
import com.moovpark.moovparkbackend.models.enums.RequestType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TeacherManagementService;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TeacherManagementServiceImpl implements TeacherManagementService {

    private final TeacherRepository teacherRepository;
    private final TeacherRequestRepository requestRepository;
    private final CertificateRepository certificateRepository;
    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileService fileService;
    private final RevalidationService revalidationService;
    private final EmailService emailService;
    private final PlanQuotaValidator quotaValidator;
    private final FlexibleAddonService flexibleAddonService;
    private final ClassScheduleRepository classScheduleRepository;
    private final ClassRepository classRepository;
    private final TeacherZoneAssignmentRepository assignmentRepository;
    private final ApplicationEventPublisher eventPublisher;

    private void publishTeacherTranslation(Teacher teacher, String field, String text, Integer partnerId) {
        String sourceLang = partnerRepository.findById(partnerId).map(Partner::getSourceLang).orElse(null);
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "teacher", teacher.getId(), field, text, sourceLang, partnerId));
    }

    // ══════════════════════════════════════════════════════════
    //                         CRUD
    // ══════════════════════════════════════════════════════════

    /** Center-aware: CENTER sees all teachers under hierarchy, PARTNER sees own. */
    @Override
    @Transactional(readOnly = true)
    public List<TeacherSummary> listTeachers(Integer partnerId) {
        var partner = findPartner(partnerId);
        var teachers = loadTeachersByCenterAwareness(partner);
        return teachers.stream().map(this::toSummary).toList();
    }

    /**
     * Paginated teachers — center-aware + search.
     * WHY resolve effective partnerIds o service layer?
     *   → CENTER xem teachers cua minh + sub-partners. PARTNER chi xem teachers cua minh.
     *     Logic resolve nay khong nen leak vao repository — repo chi nhan IN clause.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<TeacherSummary> pageTeachers(Integer partnerId, String search, Pageable pageable) {
        // Dual-mode resolve: zone -> via assignment; root -> via rootTenantId.
        var partner = findPartner(partnerId);
        Integer effectiveRoot = partner.getParentId() != null ? partner.getParentId() : partner.getId();

        String normalizedSearch = (search == null) ? "" : search.trim();
        Page<Integer> idPage;
        if (partner.getParentId() != null) {
            // Zone caller — scope theo assignment (page bang query rieng).
            idPage = teacherRepository.pageAssignedToZoneIds(partner.getId(), normalizedSearch, com.moovpark.moovparkbackend.utils.IdentityBlindIndex.searchHash(normalizedSearch), pageable);
        } else {
            idPage = teacherRepository.pageTeacherIds(effectiveRoot, normalizedSearch, com.moovpark.moovparkbackend.utils.IdentityBlindIndex.searchHash(normalizedSearch), pageable);
        }
        if (idPage.isEmpty()) return new PageImpl<>(List.of(), pageable, idPage.getTotalElements());

        List<Integer> orderedIds = idPage.getContent();
        List<Teacher> teachers = teacherRepository.findByIdInWithCertificates(orderedIds);

        Map<Integer, Teacher> byId = teachers.stream()
                .collect(Collectors.toMap(Teacher::getId, t -> t, (a, b) -> a));

        List<TeacherSummary> summaries = orderedIds.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .map(this::toSummary)
                .toList();

        return new PageImpl<>(summaries, pageable, idPage.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public TeacherDetail getTeacher(Integer teacherId, Integer partnerId) {
        var teacher = teacherRepository.findWithCertificatesById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found."));
        // Chỉ xem được giáo viên cùng tenant gốc (zone con → tenant cha). Khác tenant: 404, như không tồn tại.
        var partner = findPartner(partnerId);
        Integer effectiveRoot = partner.getParentId() != null ? partner.getParentId() : partner.getId();
        if (!effectiveRoot.equals(teacher.getRootTenantId())) {
            throw new ResourceNotFoundException("Teacher not found.");
        }
        return toDetail(teacher);
    }

    /**
     * Story:
     * 1. Create User account with TEACHER role
     * 2. Create Teacher linked to User + Partner
     * 3. Upload certificate files + create Certificate records
     */
    @Override
    @Transactional
    public void createTeacher(CreateTeacherRequest request, MultipartFile avatarFile,
                              MultipartFile[] certificateFiles, String[] certificateTitles,
                              Integer partnerId) {
        createTeacherInPool(request, avatarFile, certificateFiles, certificateTitles, partnerId);
    }

    @Override
    @Transactional
    public void createTeacherForBranch(CreateTeacherRequest request, MultipartFile avatarFile,
                                       MultipartFile[] certificateFiles, String[] certificateTitles,
                                       Integer rootTenantId, Integer branchId, Integer assignedBy) {
        if (!partnerRepository.existsByIdAndParentId(branchId, rootTenantId)) {
            throw new BusinessException("Invalid branch or the branch is not under this center.");
        }
        Teacher teacher = createTeacherInPool(request, avatarFile, certificateFiles, certificateTitles, rootTenantId);
        // Gán ngay trong cùng transaction: tách ra 2 lượt gọi thì lỗi ở bước gán sẽ để lại
        //   giáo viên "mồ côi" mà chính chi nhánh vừa tạo cũng không nhìn thấy (danh sách của
        //   chi nhánh lọc theo phân công).
        assignmentRepository.save(TeacherZoneAssignment.builder()
                .teacherId(teacher.getId())
                .zoneId(branchId)
                .assignedBy(assignedBy)
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public void assertManagedByBranch(Integer teacherId, Integer rootTenantId, Integer branchId) {
        findOwnedTeacher(teacherId, rootTenantId);
        List<Integer> zoneIds = assignmentRepository.findActiveZoneIds(teacherId, AssignmentStatus.ACTIVE);
        if (zoneIds.isEmpty() || zoneIds.stream().anyMatch(z -> !z.equals(branchId))) {
            throw new ForbiddenException(
                    "This teacher also works at other branches — only the center can change this profile.");
        }
    }

    private Teacher createTeacherInPool(CreateTeacherRequest request, MultipartFile avatarFile,
                                        MultipartFile[] certificateFiles, String[] certificateTitles,
                                        Integer partnerId) {
        // Quota gate (plan_limits): chan khi cham tran so GV cua goi.
        quotaValidator.assertCanAdd(QuotaResource.TEACHER, partnerId);
        // WHY email AS username: simpler mental model — one identifier for everything.
        // Admin no longer needs to remember/share a separate username.
        guardUsernameAvailable(request.email());

        // WHY tạo password phía server: tránh FE hard-code thuật toán + đảm bảo entropy.
        var tempPassword = generateTempPassword();

        var user = createUserAccount(request, tempPassword);
        var avatarUrl = uploadAvatar(avatarFile);
        var teacher = createTeacherRecord(request, user.getId(), partnerId, avatarUrl);
        publishTeacherTranslation(teacher, "degree", teacher.getDegree(), partnerId);
        publishTeacherTranslation(teacher, "areaOfExpertise", teacher.getAreaOfExpertise(), partnerId);
        publishTeacherTranslation(teacher, "yearsOfExperience", teacher.getYearsOfExperience(), partnerId);
        uploadCertificates(teacher.getId(), certificateFiles, certificateTitles);

        // WHY gửi email SAU persist: đảm bảo teacher tồn tại trong DB trước khi gửi credential.
        // Nếu persist fail → rollback → không gửi email rác chứa credential vô nghĩa.
        // @Async trong EmailService: không block transaction, teacher vẫn được tạo ngay.
        emailService.sendNewAccountEmail(
                request.email(),
                request.email(),  // username = email
                tempPassword,
                "Teacher"
        );

        log.info("Teacher created: name={}, partnerId={}, credentialEmailSent=true",
                request.fullName(), partnerId);
        revalidationService.invalidateByPartnerId(partnerId);
        return teacher;
    }

    /** WHY: Bi-directional sync — Teacher.isActive AND User.isActive must stay in sync. */
    @Override
    @Transactional
    public ToggleTeacherStatusResult toggleStatus(Integer teacherId, boolean active, Integer partnerId) {
        var teacher = findOwnedTeacher(teacherId, partnerId);
        teacher.setActive(active);

        syncUserActiveStatus(teacher.getUserId(), active);
        log.info("Teacher status toggled: id={}, active={}", teacherId, active);
        // WHY invalidate khi toggle? getPublicTeachers() filter isActive=true → teacher
        // tat → bien mat khoi landing; bat → xuat hien lai. Cache phai duoc xoa.
        revalidationService.invalidateByPartnerId(partnerId);

        // ROLE-AUDIT P1-11 (22/09/2026, sửa lại cùng ngày sau khi chỉ ra mâu thuẫn với
        // P1-4): khoá GV (active=false) KHÔNG còn chặn theo lịch tương lai — cắt quyền
        // truy cập là hành động bảo mật, phải luôn thực hiện được ngay (vd nghi lộ tài
        // khoản, cần khoá GẤP), không được phụ thuộc vào việc đã xếp lại người dạy hay
        // chưa. Danh sách lịch tương lai chỉ mang tính THÔNG BÁO — trả về để quản lý tự
        // xếp người thay, không chặn gì cả. Mở khoá (active=true) không có buổi nào
        // "mồ côi" cần báo, luôn rỗng.
        List<FutureScheduleSummary> futureSchedules = List.of();
        if (!active) {
            futureSchedules = classScheduleRepository.findByTeacherIdAndDateGreaterThanEqualAndStatus(
                            teacherId, LocalDate.now(),
                            com.moovpark.moovparkbackend.models.enums.ScheduleStatus.SCHEDULED)
                    .stream()
                    .map(s -> new FutureScheduleSummary(
                            s.getId(),
                            s.getClassId(),
                            classRepository.findById(s.getClassId()).map(ClassEntity::getClassName).orElse(null),
                            s.getDate()))
                    .toList();
        }
        return new ToggleTeacherStatusResult(active, futureSchedules);
    }

    @Override
    @Transactional
    public void toggleShowOnWeb(Integer teacherId, boolean showOnWeb, Integer partnerId) {
        var teacher = findOwnedTeacher(teacherId, partnerId);
        teacher.setShowOnWeb(showOnWeb);
        teacherRepository.save(teacher);
        log.info("Teacher showOnWeb toggled: id={}, showOnWeb={}", teacherId, showOnWeb);
        revalidationService.invalidateByPartnerId(partnerId);
    }

    @Override
    @Transactional
    public void updateTeacher(Integer teacherId, UpdateTeacherRequest request, MultipartFile avatarFile,
                              MultipartFile[] certificateFiles, String[] certificateTitles, Integer partnerId) {
        var teacher = findOwnedTeacher(teacherId, partnerId);
        boolean degreeChanged = !Objects.equals(request.degree(), teacher.getDegree());
        boolean expertiseChanged = !Objects.equals(request.areaOfExpertise(), teacher.getAreaOfExpertise());
        boolean yearsChanged = !Objects.equals(request.yearsOfExperience(), teacher.getYearsOfExperience());
        
        teacher.setFullName(request.fullName());
        teacher.setEmail(request.email());
        teacher.setDegree(request.degree());
        teacher.setDateOfBirth(request.dateOfBirth());
        teacher.setGender(request.gender());
        teacher.setPhoneNumber(request.phoneNumber());
        teacher.setAddress(request.address());
        teacher.setAreaOfExpertise(request.areaOfExpertise());
        teacher.setYearsOfExperience(request.yearsOfExperience());
        teacher.setPortfolioUrl(request.portfolioUrl());
        teacher.setTellUs(request.tellUs());
        teacher.setJobCategoryId(request.jobCategoryId());

        if (avatarFile != null && !avatarFile.isEmpty()) {
            teacher.setAvatar(uploadAvatar(avatarFile));
        }

        if (certificateFiles != null && certificateFiles.length > 0) {
            uploadCertificates(teacherId, certificateFiles, certificateTitles);
        }

        var user = userRepository.findById(teacher.getUserId()).orElseThrow();
        user.setEmail(request.email());
        user.setFullName(request.fullName());
        userRepository.save(user);
        Teacher savedTeacher = teacherRepository.save(teacher);
        if (degreeChanged) publishTeacherTranslation(savedTeacher, "degree", savedTeacher.getDegree(), partnerId);
        if (expertiseChanged) publishTeacherTranslation(savedTeacher, "areaOfExpertise", savedTeacher.getAreaOfExpertise(), partnerId);
        if (yearsChanged) publishTeacherTranslation(savedTeacher, "yearsOfExperience", savedTeacher.getYearsOfExperience(), partnerId);

        log.info("Teacher updated: id={}, partnerId={}", teacherId, partnerId);
        revalidationService.invalidateByPartnerId(partnerId);
    }

    @Override
    @Transactional
    public void deleteCertificate(Integer teacherId, Integer certificateId, Integer partnerId) {
        // Validate teacher ownership first
        findOwnedTeacher(teacherId, partnerId);
        
        var cert = certificateRepository.findById(certificateId)
                .orElseThrow(() -> new ResourceNotFoundException("Certificate not found."));
                
        if (!cert.getTeacherId().equals(teacherId)) {
            throw new BusinessException("Certificate does not belong to this teacher.");
        }
        
        certificateRepository.delete(cert);
        log.info("Certificate deleted: id={}, teacherId={}", certificateId, teacherId);
        revalidationService.invalidateByPartnerId(partnerId);
    }

    // ══════════════════════════════════════════════════════════
    //                   INVITATIONS (Premium)
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public List<InvitableTeacher> listInvitableTeachers(Integer partnerId) {
        guardRecruitmentFeature(partnerId);
        return teacherRepository.findByRootTenantIdIsNull()
                .stream()
                .map(t -> new InvitableTeacher(t.getId(), t.getFullName(), t.getEmail(), t.getAreaOfExpertise()))
                .toList();
    }

    /**
     * Story:
     * 1. Guard: teacher exists + not already assigned
     * 2. Guard: no duplicate pending invitation
     * 3. Create TeacherRequest with type=INVITATION
     */
    @Override
    @Transactional
    public void sendInvitation(Integer teacherId, Integer partnerId) {
        var teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found."));

        guardTeacherNotAssigned(teacher, partnerId);
        guardNoDuplicatePendingRequest(teacherId, partnerId);

        var request = TeacherRequest.builder()
                .requestType(RequestType.INVITATION)
                .teacherId(teacherId)
                .partnerId(partnerId)
                .status(TeacherRequest.STATUS_PENDING)
                .sentAt(LocalDateTime.now())
                .build();

        requestRepository.save(request);
        log.info("Invitation sent: teacher={}, partner={}", teacherId, partnerId);
    }

    // ══════════════════════════════════════════════════════════
    //                  APPLICATIONS (Premium)
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public List<RequestSummary> listApplications(Integer partnerId) {
        guardRecruitmentFeature(partnerId);
        return requestRepository.findByPartnerIdAndRequestTypeOrderBySentAtDesc(partnerId, RequestType.APPLICATION)
                .stream()
                .map(this::toRequestSummary)
                .toList();
    }

    /**
     * THE CRITICAL WORKFLOW — ApproveApplication.
     * <p>
     * Story:
     * 1. Find + validate request ownership
     * 2. Rich Domain: request.approve() (state guard in entity)
     * 3. Assign teacher to this partner
     * 4. Auto-reject all other pending applications for same teacher
     */
    @Override
    @Transactional
    public void approveApplication(Integer requestId, Integer partnerId) {
        var request = findOwnedRequest(requestId, partnerId);
        var teacher = teacherRepository.findById(request.getTeacherId())
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found."));

        guardTeacherNotAssigned(teacher, partnerId);
        // Approve gắn một giáo viên mới vào tenant, nên phải tiêu thụ cùng quota
        // với luồng tạo trực tiếp. Nếu không, Trial có thể bypass qua đơn ứng tuyển.
        quotaValidator.assertCanAdd(QuotaResource.TEACHER, partnerId);

        // Rich Domain: entity enforces state transition
        request.approve();

        // WHY: approveApplication chay khi root admin (CENTER/COMPLEX) duyet don ung
        // tuyen — partnerId truyen vao chinh la id cua root tenant tu JWT.
        teacher.setRootTenantId(partnerId);

        // Auto-reject all other pending applications for this teacher
        autoRejectOtherApplications(request.getTeacherId(), requestId);

        log.info("Application approved: request={}, teacher={} → partner={}", requestId, teacher.getId(), partnerId);
        // Approve = teacher gan vao partner → xuat hien tren landing → invalidate cache.
        revalidationService.invalidateByPartnerId(partnerId);
    }

    @Override
    @Transactional
    public void rejectApplication(Integer requestId, Integer partnerId) {
        var request = findOwnedRequest(requestId, partnerId);

        // Rich Domain: entity enforces "cannot reject already approved"
        request.reject();

        log.info("Application rejected: request={}", requestId);
    }

    @Override
    @Transactional
    public void applyAsTeacher(PublicTeacherApplyRequest request, MultipartFile cvFile) {
        guardUsernameAvailable(request.email());

        var tempPassword = generateTempPassword();

        // 1. Create User
        var user = User.builder()
                .username(request.email())
                .password(passwordEncoder.encode(tempPassword))
                .email(request.email())
                .fullName(request.fullName())
                .roles(Set.of(UserRole.TEACHER))
                .build();
        userRepository.save(user);

        // 2. Create Teacher — pending application, rootTenantId = NULL
        //    cho den khi admin (Complex/Center) duyet va gan vao tenant cua ho.
        //    Map theo form "Moov Network": vi tri (chon nhieu) + hinh thuc lam viec ->
        //    areaOfExpertise; mon the manh + tom tat kinh nghiem -> tellUs.
        var positions = request.desiredPositions() == null ? List.<String>of() : request.desiredPositions();
        var areaOfExpertise = String.join(", ", positions);
        if (request.workType() != null && !request.workType().isBlank()) {
            areaOfExpertise = areaOfExpertise.isBlank()
                    ? request.workType().trim()
                    : areaOfExpertise + " (" + request.workType().trim() + ")";
        }

        var tellUs = request.experienceSummary() == null ? "" : request.experienceSummary().trim();
        if (request.strongSubject() != null && !request.strongSubject().isBlank()) {
            tellUs = "Thế mạnh: " + request.strongSubject().trim()
                    + (tellUs.isBlank() ? "" : "\n\n" + tellUs);
        }

        var teacher = Teacher.builder()
                .userId(user.getId())
                .rootTenantId(null) // pending — admin approve se set
                .fullName(request.fullName())
                .email(request.email())
                .phoneNumber(request.phone())
                .areaOfExpertise(areaOfExpertise)
                .tellUs(tellUs)
                .isActive(true) // Allow them to be seen by system admins
                .build();
        teacherRepository.save(teacher);

        // 3. Upload CV / Portfolio (PDF)
        if (cvFile != null && !cvFile.isEmpty()) {
            String fileUrl = fileService.saveFile(cvFile, "certificates");
            certificateRepository.save(Certificate.builder()
                    .teacherId(teacher.getId())
                    .fileUrl(fileUrl)
                    .title("CV - " + request.fullName())
                    .build());
        }

        // 4. Send Email
        emailService.sendNewAccountEmail(
                request.email(),
                request.email(),
                tempPassword,
                "Teacher"
        );

        log.info("Public teacher application received: email={}, name={}", request.email(), request.fullName());
    }

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════

    private Partner findPartner(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
    }

    private Teacher findOwnedTeacher(Integer teacherId, Integer rootTenantId) {
        // WHY rootTenantId scope (khong dung partner.parent chain nua)?
        // -> Sau V20260514, teacher denormalize rootTenantId -> O(1) scope check.
        return teacherRepository.findByIdAndRootTenantId(teacherId, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found."));
    }

    private TeacherRequest findOwnedRequest(Integer requestId, Integer partnerId) {
        var request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found."));
        if (request.getPartnerId() != partnerId) {
            throw new BusinessException("You are not authorized to process this request.");
        }
        return request;
    }

    // ──── Center-awareness ────

    /**
     * Smart loader: caller la zone -> tra ve teacher ACTIVE assigned vao zone;
     *               caller la root -> tra ve full pool cua root.
     *
     * WHY dual-mode trong cung 1 method?
     *   -> /api/partner/teachers/all duoc nhieu role goi (CENTER, COMPLEX,
     *      RECEPTION, SALES, ACADEMIC, PARTNER). Tat ca thay "teacher list"
     *      nhung scope khac nhau:
     *      - Root admin (CENTER/COMPLEX) + root staff (RECEPTION/ACADEMIC/SALES):
     *        thay full pool de quan ly / lap lich xuyen zone.
     *      - Zone admin (PARTNER): chi thay teacher da assigned vao zone -> dam
     *        bao khong tao class voi teacher zone khac.
     *   -> Smart-route o service tranh duplicate 2 endpoint + giu FE caller
     *      khong can phan biet role.
     */
    private List<Teacher> loadTeachersByCenterAwareness(Partner partner) {
        if (partner.getParentId() != null) {
            // Zone leaf -> scope theo assignment.
            return teacherRepository.findAssignedToZone(partner.getId());
        }
        return teacherRepository.findByRootTenantId(partner.getId());
    }

    // ──── Recruitment feature gate ────

    /**
     * Gate tinh nang Tuyen dung (moi giao vien + duyet ho so).
     *
     * WHY chuyen tu hardcode ordinal >= PROFESSIONAL_PLUS sang feature toggle?
     * -> Rule dung: Tuyen dung mo tu PROFESSIONAL tro len (chi Trial chan), KHONG
     *    phai Plus. Truoc day check ordinal >= PLUS la SAI → chan ca goi Professional.
     * -> Dung `allow_recruitment` (plan_limits) → data-driven: Trial=false,
     *    Pro/Plus/Enterprise=true. Doi nguong = sua plan_limits (qua /admin/system/
     *    entitlement Talent theo root tenant, khong tin vao viec an nut o frontend.
     */
    private void guardRecruitmentFeature(Integer partnerId) {
        flexibleAddonService.assertEntitled(partnerId, FlexibleAddonCode.TALENT_NETWORK);
    }

    // ──── Create flow helpers ────

    private void guardUsernameAvailable(String username) {
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException("Username '%s' is already taken.".formatted(username));
        }
    }

    private User createUserAccount(CreateTeacherRequest request, String rawPassword) {
        var user = User.builder()
                .username(request.email())  // email IS the username
                .password(passwordEncoder.encode(rawPassword))
                .email(request.email())
                .fullName(request.fullName())
                .roles(Set.of(UserRole.TEACHER))
                .build();
        return userRepository.save(user);
    }

    private Teacher createTeacherRecord(CreateTeacherRequest request, Integer userId,
                                        Integer rootTenantId, String avatarUrl) {
        // WHY rootTenantId param thay vi partnerId?
        // -> Endpoint /api/partner/teachers chi cho phep CENTER/COMPLEX role goi
        //    (xem TeacherManagementController @PreAuthorize). Khi do, partner record
        //    cua user CHINH LA root tenant. Rename de semantic ro rang.
        var teacher = Teacher.builder()
                .userId(userId)
                .rootTenantId(rootTenantId)
                .fullName(request.fullName())
                .email(request.email())
                .degree(request.degree())
                .dateOfBirth(request.dateOfBirth())
                .gender(request.gender())
                .phoneNumber(request.phoneNumber())
                .address(request.address())
                .avatar(avatarUrl)
                .areaOfExpertise(request.areaOfExpertise())
                .yearsOfExperience(request.yearsOfExperience())
                .portfolioUrl(request.portfolioUrl())
                .tellUs(request.tellUs())
                .jobCategoryId(request.jobCategoryId())
                .isActive(true)
                .build();
        return teacherRepository.save(teacher);
    }

    /** WHY 16 ký tự mixed-case + digits + symbols: đủ entropy chống brute-force tạm. */
    private String generateTempPassword() {
        var chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#$%";
        var rng = new SecureRandom();
        var sb = new StringBuilder(16);
        for (int i = 0; i < 16; i++) sb.append(chars.charAt(rng.nextInt(chars.length())));
        return sb.toString();
    }

    private String uploadAvatar(MultipartFile avatarFile) {
        if (avatarFile == null || avatarFile.isEmpty()) return null;
        // Reuse helper validate ảnh (10MB, jpg/png/gif) — đã nâng từ 5MB legacy.
        return fileService.saveImageFile(avatarFile, "avatars/teachers", 10L * 1024 * 1024);
    }

    private void uploadCertificates(Integer teacherId, MultipartFile[] files, String[] titles) {
        if (files == null) return;

        for (int i = 0; i < files.length; i++) {
            var file = files[i];
            if (file == null || file.isEmpty()) continue;

            String fileUrl = fileService.saveFile(file, "certificates");
            String title = (titles != null && i < titles.length && titles[i] != null)
                    ? titles[i]
                    : file.getOriginalFilename();

            certificateRepository.save(Certificate.builder()
                    .teacherId(teacherId)
                    .fileUrl(fileUrl)
                    .title(title)
                    .build());
        }
    }

    // ──── Invitation guards ────

    private void guardTeacherNotAssigned(Teacher teacher, Integer rootTenantId) {
        // WHY rename: rootTenantId la canonical "partner cha" sau V20260514.
        if (teacher.getRootTenantId() != null && !teacher.getRootTenantId().equals(rootTenantId)) {
            throw new BusinessException("This teacher is already associated with another tenant.");
        }
    }

    private void guardNoDuplicatePendingRequest(Integer teacherId, Integer partnerId) {
        if (requestRepository.existsByTeacherIdAndPartnerIdAndStatus(teacherId, partnerId, TeacherRequest.STATUS_PENDING)) {
            throw new BusinessException("An invitation is already pending for this teacher.");
        }
    }

    // ──── Auto-reject ────

    private void autoRejectOtherApplications(int teacherId, Integer approvedRequestId) {
        var others = requestRepository.findOtherPendingApplications(teacherId, approvedRequestId);
        for (var other : others) {
            other.reject();
        }
        log.info("Auto-rejected {} other applications for teacher={}", others.size(), teacherId);
    }

    // ──── User sync ────

    private void syncUserActiveStatus(Integer userId, boolean active) {
        if (userId == null) return;
        userRepository.findById(userId).ifPresent(user -> {
            user.setIsActive(active);
            userRepository.save(user);
        });
    }

    // ══════════════════════════════════════════════════════════
    //                   SYSTEM ADMIN
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public List<TeacherSummary> listSystemTeachers(Integer partnerId) {
        if (partnerId != null) {
            // Re-use logic to support filtering by a specific partner/center (center-aware view)
            var partner = findPartner(partnerId);
            var teachers = loadTeachersByCenterAwareness(partner);
            return teachers.stream().map(this::toSummary).toList();
        }
        
        // WHY: dùng JOIN FETCH partner + certificates để tránh N+1 khi toSummary()
        // gọi t.getPartner().getName() và t.getCertificates().size().
        return teacherRepository.findAllWithRootTenantAndCertificates().stream().map(this::toSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TeacherDetail getSystemTeacherDetail(Integer teacherId) {
        var teacher = teacherRepository.findWithCertificatesById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found."));
        return toDetail(teacher);
    }

    // ──── Mapping ────

    private TeacherSummary toSummary(Teacher t) {
        return new TeacherSummary(
                t.getId(),
                t.getFullName(),
                t.getEmail(),
                t.getPhoneNumber(),
                t.getDegree(),
                t.getAvatar(),
                t.isActive(),
                t.isShowOnWeb(),
                t.getRootTenant() != null ? t.getRootTenant().getName() : null,
                t.getCertificates() != null ? t.getCertificates().size() : 0,
                t.getJobCategoryId()
        );
    }

    private TeacherDetail toDetail(Teacher t) {
        var certs = t.getCertificates() != null
                ? t.getCertificates().stream()
                    .map(c -> new CertificateInfo(c.getId(), c.getTitle(), c.getFileUrl(), c.getExpiryDate()))
                    .toList()
                : List.<CertificateInfo>of();

        return new TeacherDetail(
                t.getId(), t.getFullName(), t.getEmail(), t.getPhoneNumber(),
                t.getDegree(), t.isActive(), t.isShowOnWeb(), t.getDateOfBirth(), t.getGender(),
                t.getAddress(), t.getAvatar(), t.getAreaOfExpertise(),
                t.getYearsOfExperience(), t.getPortfolioUrl(), t.getTellUs(),
                t.getJobCategoryId(),
                certs
        );
    }

    private RequestSummary toRequestSummary(TeacherRequest r) {
        return new RequestSummary(
                r.getId(),
                r.getTeacherId(),
                r.getTeacher() != null ? r.getTeacher().getFullName() : null,
                r.getTeacher() != null ? r.getTeacher().getEmail() : null,
                r.getRequestType().name(),
                r.getStatus(),
                r.getMessage(),
                r.getSentAt(),
                r.getRespondedAt()
        );
    }
}
