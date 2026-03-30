package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.services.StaffService;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * StaffService — nghiệp vụ quản lý nhân viên (Staff).
 *
 * Tổng hợp business logic từ:
 *   - MoovPassController.SaveStaff()
 *   - MoovPassController.ToggleStaffStatus()
 *   - AuthController.Login() — phần Staff role
 *
 * WHY Constructor Injection (@RequiredArgsConstructor):
 *   Lombok tự sinh constructor với tất cả final fields — đây là best practice Spring,
 *   không dùng @Autowired field injection vì không thể test mà không có Spring context.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StaffServiceImpl implements StaffService {

    private final StaffRepository staffRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;

    /**
     * Tạo Staff mới — tương đương MoovPassController.SaveStaff() (id == 0 branch).
     *
     * Business rules giữ nguyên:
     *  1. Kiểm tra email chưa tồn tại trong User table
     *  2. Tạo User với mật khẩu ngẫu nhiên
     *  3. Tạo Staff entity liên kết với PartnerMoovPass
     *  4. Gửi email thông báo với password
     */
    @Transactional
    public Staff createStaff(String fullName, String email, String phone,
                             String position, Integer partnerMoovPassId, Integer partnerId) {

        // 1. Kiểm tra email đã tồn tại chưa
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email này đã tồn tại trong hệ thống.");
        }

        // 2. Tạo User
        String rawPassword = passwordGenerator.generate(12);
        User newUser = User.builder()
                .username(email)
                .email(email)
                .phoneNumber(phone)
                .fullName(fullName)
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .build();
        userRepository.save(newUser);

        // 3. Tạo Staff
        Staff staff = Staff.builder()
                .userId(newUser.getId())
                .fullName(fullName)
                .email(email)
                .phone(phone)
                .position(position)
                .partnerMoovPassId(partnerMoovPassId)
                .partnerId(partnerId)
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .build();
        Staff saved = staffRepository.save(staff);

        // 4. Gửi email (async — không block transaction)
        emailService.sendNewAccountEmail(email, email, rawPassword, "Staff");

        log.info("Staff created: {} (userId={})", email, newUser.getId());
        return saved;
    }

    /**
     * Cập nhật thông tin Staff — tương đương MoovPassController.SaveStaff() (id != 0 branch).
     */
    @Transactional
    public Staff updateStaff(Integer staffId, Integer ownerPartnerMoovPassId,
                             String fullName, String email, String phone,
                             String position, boolean isActive) {

        Staff staff = staffRepository.findById(staffId)
                .filter(s -> s.getPartnerMoovPassId().equals(ownerPartnerMoovPassId))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhân viên."));

        staff.setFullName(fullName);
        staff.setEmail(email);
        staff.setPhone(phone);
        staff.setPosition(position);
        staff.setActive(isActive);

        return staffRepository.save(staff);
    }

    /**
     * Bật/tắt trạng thái hoạt động của Staff.
     * Tương đương MoovPassController.ToggleStaffStatus().
     */
    @Transactional
    public boolean toggleStatus(Integer staffId, Integer ownerPartnerMoovPassId) {
        Staff staff = staffRepository.findById(staffId)
                .filter(s -> ownerPartnerMoovPassId.equals(s.getPartnerMoovPassId()))
                .orElseThrow(() -> new IllegalArgumentException("Staff not found."));

        staff.setActive(!staff.isActive());
        staffRepository.save(staff);
        return staff.isActive();
    }

    /**
     * Lấy danh sách Staff của một PartnerMoovPass — MoovPassController.Employees().
     */
    public List<Staff> findByPartnerMoovPassId(Integer partnerMoovPassId) {
        return staffRepository.findByPartnerId(partnerMoovPassId);
    }

    /**
     * Tìm Staff active theo userId — phục vụ JWT authentication.
     * Tương đương AuthController.Login() phần Staff: "s.UserId == userId && s.isActive"
     */
    public Optional<Staff> findActiveByUserId(String userId) {
        return staffRepository.findByUserId(userId)
                .filter(Staff::isActive);
    }
}
