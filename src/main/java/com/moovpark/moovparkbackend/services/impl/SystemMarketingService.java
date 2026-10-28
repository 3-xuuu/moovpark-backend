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
 * CRUD tối thiểu cho tài khoản Marketing hệ thống (SYSTEM_MARKETING) — người dùng CRM email.
 * Mirror {@link SystemSalesService}: cùng DTO (người dùng nội bộ có đúng bấy nhiêu trường), cùng cách gửi mật khẩu.
 *
 * <p>Bảo mật: controller gọi service này gate {@code hasRole('SYSTEM_ADMIN')}; service KHÔNG tự kiểm quyền.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SystemMarketingService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;

    @Transactional(readOnly = true)
    public List<SystemSalesItem> list() {
        return userRepository.findByRole(UserRole.SYSTEM_MARKETING).stream().map(this::toItem).toList();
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
                .roles(Set.of(UserRole.SYSTEM_MARKETING))
                .build();
        userRepository.save(user);

        emailService.sendNewAccountEmail(request.email(), request.email(), rawPassword, "System Marketing");
        // Không ghi email vào log: là dữ liệu cá nhân.
        log.info("System marketing account created: userId={}", user.getId());
        return toItem(user);
    }

    /** Khoá thay vì xoá: giữ lịch sử ai đã gửi thư/ghi chú trong CRM. */
    @Transactional
    public SystemSalesItem toggleActive(Integer id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
        if (!user.getRoles().contains(UserRole.SYSTEM_MARKETING)) {
            throw new BusinessException("This account is not a system marketing account.");
        }
        user.setIsActive(!Boolean.TRUE.equals(user.getIsActive()));
        return toItem(userRepository.save(user));
    }

    private SystemSalesItem toItem(User u) {
        return new SystemSalesItem(u.getId(), u.getFullName(), u.getEmail(), u.getPhoneNumber(),
                Boolean.TRUE.equals(u.getIsActive()), u.getCreatedAt());
    }
}
