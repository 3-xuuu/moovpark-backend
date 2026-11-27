package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.StaffRequests.CreateStaffRequest;
import com.moovpark.moovparkbackend.dto.request.StaffRequests.UpdateStaffRequest;
import com.moovpark.moovparkbackend.dto.response.StaffResponses.StaffSummary;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.JobCategoryRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.StaffService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class StaffServiceImpl implements StaffService {

    private final StaffRepository staffRepository;
    private final UserRepository userRepository;
    private final PartnerRepository partnerRepository;
    private final JobCategoryRepository jobCategoryRepository;
    private final DelegationGuard delegationGuard;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;
    private final PlanQuotaValidator quotaValidator;
    private final CallerContextService callerContextService;

    @Override
    @Transactional
    public StaffSummary createStaff(CreateStaffRequest request, Integer callerPartnerId, User caller) {
        // Delegation gate (Phase 2): root luon qua; zone con phai duoc uy quyen MANAGE_STAFF.
        delegationGuard.assertDelegated(callerPartnerId, DelegatedCapability.MANAGE_STAFF);
        // Ai được gán vai trò nào (ROLE-AUDIT H5): HR không được tạo ACCOUNTANT / HR.
        assertCanManageStaff(caller, null, request.role(), false);
        // Quota gate (plan_limits): chan khi cham tran so nhan su cua goi.
        // WHY callerPartnerId (khong phai branch): quota GOP VE ROOT — validator
        //   tu resolve zone con -> parent root, dem countByRootScope. Gan staff vao
        //   branch nao cung tru vao han muc chung cua goi root. Khop quyet dinh
        //   "quota gop root" (xem project_branch_delegation).
        quotaValidator.assertCanAdd(QuotaResource.STAFF, callerPartnerId);
        // CASHIER chỉ có nghĩa khi gói có tính năng Điểm — chặn sớm thay vì để tới lúc dùng quầy.
        if (request.role() == StaffRole.CASHIER) {
            quotaValidator.assertFeatureAllowed(PlanFeature.POINTS, callerPartnerId);
        }

        JobCategory category = jobCategoryRepository.findById(request.jobCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Job category not found: " + request.jobCategoryId()));
        // HR gắn chi nhánh được (§11.10, thay Q2): chi nhánh tự tuyển; HR chi nhánh chỉ thấy
        //   tuyển dụng + nhân viên của chi nhánh mình vì mọi truy vấn đi theo node của HR.
        Integer targetPartnerId = resolveTargetBranch(request.branchId(), callerPartnerId);

        // Chức danh không bắt buộc tài khoản vẫn được cấp đăng nhập nếu nhập CẢ email lẫn vai trò hệ thống
        // (vd Thủ kho cần xem giao dịch). Chỉ có vai trò mà thiếu email → báo lỗi, không tạo "nửa vời".
        boolean optionalLogin = !category.isNeedsSystemAccount() && request.role() != null;
        if (optionalLogin && !hasText(request.email())) {
            throw new BusinessException("Please enter an email to give this person a login account.");
        }
        Staff staff;
        if (category.isNeedsSystemAccount() || optionalLogin) {
            if (!hasText(request.email())) {
                throw new BusinessException("Please enter an email — this job title requires a login account.");
            }
            if (request.role() == null) {
                throw new BusinessException("Please select a system role — this job title requires a login account.");
            }
            validateEmailNotTaken(request.email());
            User user = createUserAccount(request);
            staff = assignToPartner(user, targetPartnerId, request.role(), request.position(), category.getId());
        } else {
            // Nhân sự không tài khoản (Bảo mẫu/IT Support/Thủ kho/Tạp vụ/Bảo trì) —
            // KHÔNG tạo User, KHÔNG gán role hệ thống (không có quyền nào để gán).
            // Danh tính lưu trực tiếp trên Staff (fallback columns), xem Staff.java.
            staff = Staff.builder()
                    .partnerId(targetPartnerId)
                    .role(null)
                    .position(request.position())
                    .jobCategoryId(category.getId())
                    .fullNameFallback(request.fullName())
                    .emailFallback(hasText(request.email()) ? request.email() : null)
                    .phoneFallback(request.phone())
                    .isActive(true)
                    .build();
            staffRepository.save(staff);
        }

        log.info("Staff created: {} (category={}, needsAccount={}, branchId={}, caller={})",
                request.fullName(), category.getCode(), category.isNeedsSystemAccount(), targetPartnerId, callerPartnerId);
        return toSummary(staff);
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    /**
     * Resolve chi nhanh dich de gan staff (branch delegation Phase 1).
     *
     * <p>Rule:
     * <ul>
     *   <li>branchId NULL hoac == caller → gan o ROOT (toan chuoi).</li>
     *   <li>branchId la con TRUC TIEP cua caller → gan o zone do.</li>
     *   <li>nguoc lai → 400, chan gan cheo sang chuoi khac.</li>
     * </ul>
     *
     * <p>WHY chi cho con truc tiep (existsByIdAndParentId) thay vi de quyen tu do:
     * cay tenant chi 2 cap (root → zone/sub-partner), khong co chau. Guard 1 cap
     * la du va re (1 exists query) — khong can de quy.</p>
     */
    private Integer resolveTargetBranch(Integer branchId, Integer callerPartnerId) {
        if (branchId == null || branchId.equals(callerPartnerId)) {
            return callerPartnerId;
        }
        if (!partnerRepository.existsByIdAndParentId(branchId, callerPartnerId)) {
            throw new BusinessException(
                    "Invalid branch or the branch is not under your management.");
        }
        return branchId;
    }

    @Override
    @Transactional
    public StaffSummary updateStaff(Integer staffId, UpdateStaffRequest request, Integer partnerId, User caller) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_STAFF);
        Staff staff = findOrThrow(staffId, partnerId);
        boolean changesLoginEmail = staff.getUser() != null
                && request.email() != null
                && !request.email().equalsIgnoreCase(staff.getUser().getEmail());
        assertCanManageStaff(caller, staff, request.role(), changesLoginEmail);
        // Chỉ chặn khi GÁN MỚI role CASHIER; CASHIER cũ vẫn sửa được dù gói đã hạ.
        if (request.role() == StaffRole.CASHIER && staff.getRole() != StaffRole.CASHIER) {
            quotaValidator.assertFeatureAllowed(PlanFeature.POINTS, partnerId);
        }
        String previousEmail = staff.getUser() != null ? staff.getUser().getEmail() : null;

        // Có tài khoản: User là Single Source of Truth. Không tài khoản (nhân sự
        // taxonomy needsSystemAccount=false): sửa thẳng cột fallback trên Staff —
        // KHÔNG tự tạo tài khoản ở đây dù đổi jobCategoryId sang loại cần account,
        // đó là luồng riêng (tạo staff mới), tránh Update âm thầm cấp login mới.
        if (staff.getUser() != null) {
            User user = staff.getUser();
            if (request.fullName() != null) user.setFullName(request.fullName());
            if (request.email() != null) user.setEmail(request.email());
            if (request.phone() != null) user.setPhoneNumber(request.phone());
            userRepository.save(user);
            if (changesLoginEmail) {
                // Email đăng nhập là chìa khoá reset mật khẩu → báo về địa chỉ CŨ để
                // chủ tài khoản biết nếu bị đổi sau lưng (ROLE-AUDIT H5, đường 3).
                notifyLoginEmailChanged(previousEmail, request.email(), user.getFullName());
            }
        } else {
            if (request.fullName() != null) staff.setFullNameFallback(request.fullName());
            if (request.email() != null) staff.setEmailFallback(request.email());
            if (request.phone() != null) staff.setPhoneFallback(request.phone());
        }

        // Cập nhật staff-specific fields
        if (request.position() != null) staff.setPosition(request.position());
        if (request.role() != null) {
            // TC-A-14: role grants are the most sensitive change here, keep before/after in the audit trail.
            com.moovpark.moovparkbackend.utils.AuditChangeContext.record("role", staff.getRole(), request.role());
            staff.setRole(request.role());
            // Staff.role drives the business persona shown by the JWT/UI, while
            // User.roles drives Spring Security. They must change atomically or
            // the UI exposes the new module but every API request receives 403.
            if (staff.getUser() != null) {
                User user = staff.getUser();
                Set<UserRole> synchronizedRoles = new java.util.HashSet<>(user.getRoles());
                synchronizedRoles.removeAll(Set.of(
                        UserRole.RECEPTION, UserRole.ACADEMIC, UserRole.SALES,
                        UserRole.ACCOUNTANT, UserRole.HR, UserRole.GATE_SCANNER, UserRole.CASHIER));
                synchronizedRoles.add(mapToUserRole(request.role()));
                user.setRoles(synchronizedRoles);
                userRepository.save(user);
            }
        }
        if (request.jobCategoryId() != null) staff.setJobCategoryId(request.jobCategoryId());
        if (request.isActive() != null) {
            com.moovpark.moovparkbackend.utils.AuditChangeContext.record("isActive", staff.isActive(), request.isActive());
            staff.setActive(request.isActive());
        }

        // Chuyển chi nhánh (= staff.partnerId): null → root (toàn chuỗi); <id> → zone.
        //   TÁI DỤNG resolveTargetBranch (validate branchId ∈ {caller} ∪ con-trực-tiếp):
        //   root đổi được trong cây mình; zone caller (không có con) → luôn giữ chính nó.
        staff.setPartnerId(resolveTargetBranch(request.branchId(), partnerId));

        return toSummary(staffRepository.save(staff));
    }

    @Override
    @Transactional
    public boolean toggleStatus(Integer staffId, Integer partnerId, User caller) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_STAFF);
        Staff staff = findOrThrow(staffId, partnerId);
        assertCanManageStaff(caller, staff, null, false);
        boolean newActive = !staff.isActive();
        staff.setActive(newActive);
        staffRepository.save(staff);
        // P1-4 (ROLE-AUDIT, 22/09/2026): staffs.is_active và users.is_active PHẢI đồng
        // bộ — JwtAuthenticationFilter đọc users.is_active (qua UserDetails.isEnabled())
        // để từ chối NGAY token cũ của nhân viên vừa bị khoá, không chờ token tự hết
        // hạn. Thiếu dòng này, khoá staff không có tác dụng gì với JWT đang cầm.
        if (staff.getUser() != null) {
            User user = staff.getUser();
            user.setIsActive(newActive);
            // Khóa: đặt mốc thu hồi để bật lại sau đó không làm sống lại access/refresh token cũ (TC-A-08).
            if (!newActive) user.revokeIssuedTokens();
            userRepository.save(user);
        }
        return newActive;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StaffSummary> findByPartnerId(Integer partnerId) {
        // Doc danh sach cung gate: zone chua duoc uy quyen khong xem duoc staff (tranh leak).
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_STAFF);
        return staffRepository.findWithUserByPartnerId(partnerId).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StaffSummary> findByPartnerIdAndRole(Integer partnerId, StaffRole role) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_STAFF);
        return staffRepository.findWithUserByPartnerIdAndRole(partnerId, role).stream()
                .map(this::toSummary)
                .toList();
    }

    // ──────────────────── Private helpers (story-telling) ────────────────────

    /**
     * Ai được sửa hồ sơ nào, gán vai trò nào (ROLE-AUDIT H5).
     *
     * <ul>
     *   <li>Chủ trường (Partner account): mọi vai trò, mọi hồ sơ.</li>
     *   <li>Nhân viên (chỉ HR tới được đây nhờ {@code @PreAuthorize}):
     *     không tự sửa hồ sơ của mình; chỉ gán vai trò trong {@link StaffRole#HR_ASSIGNABLE};
     *     không đụng hồ sơ đang giữ ACCOUNTANT / HR; không đổi email đăng nhập của người khác
     *     (email = chìa khoá reset mật khẩu → chiếm tài khoản).</li>
     * </ul>
     *
     * @param target  hồ sơ bị sửa; {@code null} khi tạo mới.
     * @param newRole vai trò muốn gán; {@code null} khi không đổi.
     */
    private void assertCanManageStaff(User caller, Staff target, StaffRole newRole, boolean changesLoginEmail) {
        CallerContext ctx = callerContextService.resolve(caller);
        if (ctx.isOwner()) return;

        if (target != null && ctx.staffId() != null && ctx.staffId().equals(target.getId())) {
            throw new ForbiddenException("You cannot edit your own staff profile.");
        }
        if (newRole != null && !StaffRole.HR_ASSIGNABLE.contains(newRole)) {
            throw new ForbiddenException("Only the school owner can grant the role " + newRole + ".");
        }
        if (target != null && target.getRole() != null && !StaffRole.HR_ASSIGNABLE.contains(target.getRole())) {
            throw new ForbiddenException("Only the school owner can edit profiles with the role " + target.getRole() + ".");
        }
        if (changesLoginEmail) {
            throw new ForbiddenException("Only the school owner can change a staff member's login email.");
        }
    }

    private void notifyLoginEmailChanged(String previousEmail, String newEmail, String fullName) {
        if (!hasText(previousEmail)) return;
        String html = """
                <p>Xin chào %s,</p>
                <p>Email đăng nhập MoovPark của bạn vừa được chủ trung tâm đổi từ
                <b>%s</b> sang <b>%s</b>.</p>
                <p>Nếu bạn không yêu cầu thay đổi này, hãy liên hệ chủ trung tâm ngay.</p>
                """.formatted(fullName != null ? fullName : "", previousEmail, newEmail);
        emailService.sendEmail(previousEmail, "[MoovPark] Email đăng nhập của bạn đã được thay đổi", html);
    }

    private void validateEmailNotTaken(String email) {
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already exists: " + email);
        }
    }

    private User createUserAccount(CreateStaffRequest request) {
        String rawPassword = passwordGenerator.generate(12);

        // WHY: Map StaffRole → UserRole cho Spring Security authorization
        UserRole userRole = mapToUserRole(request.role());

        User user = User.builder()
                .username(request.email())
                .email(request.email())
                .phoneNumber(request.phone())
                .fullName(request.fullName())
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .roles(Set.of(userRole))
                .build();
        userRepository.save(user);

        emailService.sendNewAccountEmail(request.email(), request.email(), rawPassword, request.role().name());
        return user;
    }

    private Staff assignToPartner(User user, Integer partnerId, StaffRole role, String position, Integer jobCategoryId) {
        Staff staff = Staff.builder()
                .userId(user.getId())
                .partnerId(partnerId)
                .role(role)
                .position(position)
                .jobCategoryId(jobCategoryId)
                .isActive(true)
                .build();
        Staff saved = staffRepository.save(staff);
        // WHY: Set transient user ref cho toSummary() dùng ngay, tránh extra query
        saved.setUser(user);
        return saved;
    }

    /**
     * Tim staff trong pham vi root-scope cua caller (root + zone con).
     * WHY khong dung exact partnerId: staff co the gan o zone con — root admin
     * (callerPartnerId = rootId) van phai update/toggle duoc. findByIdAndRootScopeWithUser
     * dam bao caller chi cham toi staff trong cay cua minh, khong cheo chuoi.
     */
    private Staff findOrThrow(Integer staffId, Integer callerPartnerId) {
        return staffRepository.findByIdAndRootScopeWithUser(staffId, callerPartnerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Staff not found: id=" + staffId + ", scope=" + callerPartnerId));
    }

    /**
     * WHY: StaffRole (business) ≠ UserRole (security).
     * Nhưng cần mapping để Spring Security biết authorize endpoint nào.
     */
    private UserRole mapToUserRole(StaffRole staffRole) {
        return switch (staffRole) {
            case RECEPTION -> UserRole.RECEPTION;
            case ACADEMIC -> UserRole.ACADEMIC;
            case SALES -> UserRole.SALES;
            case ACCOUNTANT -> UserRole.ACCOUNTANT;
            case HR -> UserRole.HR;
            case GATE_SCANNER -> UserRole.GATE_SCANNER;
            case CASHIER -> UserRole.CASHIER;
        };
    }

    private StaffSummary toSummary(Staff s) {
        // branchName: list/lookup queries da LEFT JOIN FETCH partner; create path
        //   lazy-load trong transaction. Null-safe cho staff legacy thieu partner ref.
        String branchName = s.getPartner() != null ? s.getPartner().getName() : null;
        return new StaffSummary(
                s.getId(), s.getUserId(),
                s.getFullName(), s.getEmail(), s.getPhone(),
                s.getRole(), s.getPosition(), s.getJobCategoryId(), s.isActive(),
                s.getPartnerId(), branchName,
                s.getCreatedAt()
        );
    }
}
