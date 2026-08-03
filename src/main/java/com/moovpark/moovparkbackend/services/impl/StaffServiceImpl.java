package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.StaffRequests.CreateStaffRequest;
import com.moovpark.moovparkbackend.dto.request.StaffRequests.UpdateStaffRequest;
import com.moovpark.moovparkbackend.dto.response.StaffResponses.StaffSummary;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.StaffService;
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
    private final DelegationGuard delegationGuard;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;
    private final PlanQuotaValidator quotaValidator;

    @Override
    @Transactional
    public StaffSummary createStaff(CreateStaffRequest request, Integer callerPartnerId) {
        // Delegation gate (Phase 2): root luon qua; zone con phai duoc uy quyen MANAGE_STAFF.
        delegationGuard.assertDelegated(callerPartnerId, DelegatedCapability.MANAGE_STAFF);
        // Quota gate (plan_limits): chan khi cham tran so nhan su cua goi.
        // WHY callerPartnerId (khong phai branch): quota GOP VE ROOT — validator
        //   tu resolve zone con -> parent root, dem countByRootScope. Gan staff vao
        //   branch nao cung tru vao han muc chung cua goi root. Khop quyet dinh
        //   "quota gop root" (xem project_branch_delegation).
        quotaValidator.assertCanAdd(QuotaResource.STAFF, callerPartnerId);
        validateEmailNotTaken(request.email());

        Integer targetPartnerId = resolveTargetBranch(request.branchId(), callerPartnerId);

        User user = createUserAccount(request);
        Staff staff = assignToPartner(user, targetPartnerId, request.role(), request.position());

        log.info("Staff [{}] created: {} (branchId={}, caller={})",
                request.role(), request.email(), targetPartnerId, callerPartnerId);
        return toSummary(staff);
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
                    "Chi nhánh không hợp lệ hoặc không thuộc quyền quản lý của bạn.");
        }
        return branchId;
    }

    @Override
    @Transactional
    public StaffSummary updateStaff(Integer staffId, UpdateStaffRequest request, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_STAFF);
        Staff staff = findOrThrow(staffId, partnerId);

        // WHY: Cập nhật thông tin cá nhân trên User (Single Source of Truth)
        User user = staff.getUser();
        if (request.fullName() != null) user.setFullName(request.fullName());
        if (request.email() != null) user.setEmail(request.email());
        if (request.phone() != null) user.setPhoneNumber(request.phone());
        userRepository.save(user);

        // Cập nhật staff-specific fields
        if (request.position() != null) staff.setPosition(request.position());
        if (request.role() != null) staff.setRole(request.role());
        if (request.isActive() != null) staff.setActive(request.isActive());

        // Chuyển chi nhánh (= staff.partnerId): null → root (toàn chuỗi); <id> → zone.
        //   TÁI DỤNG resolveTargetBranch (validate branchId ∈ {caller} ∪ con-trực-tiếp):
        //   root đổi được trong cây mình; zone caller (không có con) → luôn giữ chính nó.
        staff.setPartnerId(resolveTargetBranch(request.branchId(), partnerId));

        return toSummary(staffRepository.save(staff));
    }

    @Override
    @Transactional
    public boolean toggleStatus(Integer staffId, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_STAFF);
        Staff staff = findOrThrow(staffId, partnerId);
        staff.setActive(!staff.isActive());
        staffRepository.save(staff);
        return staff.isActive();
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

    private Staff assignToPartner(User user, Integer partnerId, StaffRole role, String position) {
        Staff staff = Staff.builder()
                .userId(user.getId())
                .partnerId(partnerId)
                .role(role)
                .position(position)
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
        };
    }

    private StaffSummary toSummary(Staff s) {
        // branchName: list/lookup queries da LEFT JOIN FETCH partner; create path
        //   lazy-load trong transaction. Null-safe cho staff legacy thieu partner ref.
        String branchName = s.getPartner() != null ? s.getPartner().getName() : null;
        return new StaffSummary(
                s.getId(), s.getUserId(),
                s.getFullName(), s.getEmail(), s.getPhone(),
                s.getRole(), s.getPosition(), s.isActive(),
                s.getPartnerId(), branchName,
                s.getCreatedAt()
        );
    }
}
