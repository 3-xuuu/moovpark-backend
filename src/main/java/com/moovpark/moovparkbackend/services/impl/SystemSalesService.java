package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.SystemSalesRequests.CreateSystemSales;
import com.moovpark.moovparkbackend.dto.response.SystemSalesResponses.SystemSalesItem;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * SystemSalesService — CRUD tối thiểu cho tài khoản Sales hệ thống (SYSTEM_SALES).
 * Mirror SystemAccountantService (cùng lý do: phạm vi hẹp, không có biến thể impl
 * thay thế → interface chỉ thêm boilerplate).
 *
 * Bảo mật: controller gọi service này đã gate hasRole('SYSTEM_ADMIN'). Service
 * KHÔNG tự nhận role → tránh nhầm tưởng nó tự bảo vệ.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SystemSalesService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;

    @Transactional(readOnly = true)
    public List<SystemSalesItem> list() {
        return userRepository.findByRole(UserRole.SYSTEM_SALES)
                .stream().map(this::toItem).toList();
    }

    @Transactional
    public SystemSalesItem create(CreateSystemSales request) {
        return toItem(createAccount(request.fullName(), request.email(), request.phone()));
    }

    /**
     * Tạo tài khoản SYSTEM_SALES với mật khẩu tạm gửi qua email. Dùng chung cho admin (màn Nhân sự nền tảng) và giám đốc nước
     * (màn Đội của tôi, {@code CrmTeamService}) để hai đường không lệch quy tắc. Nơi gọi tự kiểm quyền.
     */
    @Transactional
    public User createAccount(String fullName, String email, String phone) {
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException("EMAIL_IN_USE", "Email is already in use: " + email);
        }

        String rawPassword = passwordGenerator.generate(12);
        User user = User.builder()
                .username(email)
                .email(email)
                .fullName(fullName)
                .phoneNumber(phone)
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .roles(Set.of(UserRole.SYSTEM_SALES))
                .build();
        userRepository.save(user);

        // Tái dùng template "tài khoản mới" — role hiển thị để user biết quyền.
        emailService.sendNewAccountEmail(email, email, rawPassword, "System Sales");

        log.info("System sales created: {}", email);
        return user;
    }

    /**
     * Đặt mật khẩu tạm mới và gửi email cho chính chủ tài khoản. Mật khẩu không trả về cho người bấm (giám đốc/admin chỉ
     * biết là đã gửi), nên người quản lý không đăng nhập thay nhân viên được.
     */
    @Transactional
    public void sendNewTemporaryPassword(User user) {
        String rawPassword = passwordGenerator.generate(12);
        user.setPassword(passwordEncoder.encode(rawPassword));
        userRepository.save(user);
        emailService.sendNewAccountEmail(user.getEmail(), user.getEmail(), rawPassword, "System Sales");
        log.info("System sales temporary password re-sent: user {}", user.getId());
    }

    /**
     * Bật/tắt tài khoản. WHY toggle thay vì delete?
     *   Giữ audit trail (ai từng là sales) → cần khi tra lại investment cũ do
     *   người này phụ trách. isActive=false → login bị chặn mà không mất lịch sử.
     */
    @Transactional
    public SystemSalesItem toggleActive(Integer id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
        if (!user.getRoles().contains(UserRole.SYSTEM_SALES)) {
            throw new BusinessException("This account is not a system sales account.");
        }
        user.setIsActive(!Boolean.TRUE.equals(user.getIsActive()));
        userRepository.save(user);
        return toItem(user);
    }

    private SystemSalesItem toItem(User u) {
        return new SystemSalesItem(
                u.getId(), u.getFullName(), u.getEmail(), u.getPhoneNumber(),
                Boolean.TRUE.equals(u.getIsActive()), u.getCreatedAt());
    }
}
