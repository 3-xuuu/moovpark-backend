package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.StaffRequests.CreateStaffRequest;
import com.moovpark.moovparkbackend.dto.request.StaffRequests.UpdateStaffRequest;
import com.moovpark.moovparkbackend.dto.response.StaffResponses.StaffSummary;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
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
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;
    private final PlanQuotaValidator quotaValidator;

    @Override
    @Transactional
    public StaffSummary createStaff(CreateStaffRequest request, Integer partnerId) {
        // Quota gate (plan_limits): chan khi cham tran so nhan su cua goi.
        quotaValidator.assertCanAdd(QuotaResource.STAFF, partnerId);
        validateEmailNotTaken(request.email());

        User user = createUserAccount(request);
        Staff staff = assignToPartner(user, partnerId, request.role(), request.position());

        log.info("Staff [{}] created: {} (partnerId={})", request.role(), request.email(), partnerId);
        return toSummary(staff);
    }

    @Override
    @Transactional
    public StaffSummary updateStaff(Integer staffId, UpdateStaffRequest request, Integer partnerId) {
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

        return toSummary(staffRepository.save(staff));
    }

    @Override
    @Transactional
    public boolean toggleStatus(Integer staffId, Integer partnerId) {
        Staff staff = findOrThrow(staffId, partnerId);
        staff.setActive(!staff.isActive());
        staffRepository.save(staff);
        return staff.isActive();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StaffSummary> findByPartnerId(Integer partnerId) {
        return staffRepository.findWithUserByPartnerId(partnerId).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StaffSummary> findByPartnerIdAndRole(Integer partnerId, StaffRole role) {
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

    private Staff findOrThrow(Integer staffId, Integer partnerId) {
        return staffRepository.findByIdAndPartnerIdWithUser(staffId, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Staff not found: id=" + staffId + ", partnerId=" + partnerId));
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
            case GATE_SCANNER -> UserRole.GATE_SCANNER;
        };
    }

    private StaffSummary toSummary(Staff s) {
        return new StaffSummary(
                s.getId(), s.getUserId(),
                s.getFullName(), s.getEmail(), s.getPhone(),
                s.getRole(), s.getPosition(), s.isActive(),
                s.getCreatedAt()
        );
    }
}
