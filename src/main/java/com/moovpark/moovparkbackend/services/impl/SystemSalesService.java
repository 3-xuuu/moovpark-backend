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
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException("Email is already in use: " + request.email());
        }

        String rawPassword = passwordGenerator.generate(12);
        User user = User.builder()
                .username(request.email())
                .email(request.email())
                .fullName(request.fullName())
                .phoneNumber(request.phone())
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .roles(Set.of(UserRole.SYSTEM_SALES))
                .build();
        userRepository.save(user);

        // Tái dùng template "tài khoản mới" — role hiển thị để user biết quyền.
        emailService.sendNewAccountEmail(request.email(), request.email(), rawPassword, "System Sales");

        log.info("System sales created: {}", request.email());
        return toItem(user);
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
