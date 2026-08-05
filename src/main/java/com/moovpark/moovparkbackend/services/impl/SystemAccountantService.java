package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.SystemAccountantRequests.CreateSystemAccountant;
import com.moovpark.moovparkbackend.dto.response.SystemAccountantResponses.SystemAccountantItem;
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
 * SystemAccountantService — CRUD tối thiểu cho tài khoản Kế toán hệ thống.
 *
 * WHY service concret (không interface)?
 *   Phạm vi hẹp (admin tạo/list/khoá kế toán hệ thống), không có biến thể impl
 *   thay thế → interface chỉ thêm boilerplate. Các service nghiệp vụ lớn mới tách
 *   interface/impl. Giữ đơn giản theo KISS.
 *
 * Bảo mật: controller gọi service này đã gate hasRole('SYSTEM_ADMIN'). Service
 * KHÔNG tự nhận role → tránh nhầm tưởng nó tự bảo vệ.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SystemAccountantService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;

    @Transactional(readOnly = true)
    public List<SystemAccountantItem> list() {
        return userRepository.findByRole(UserRole.SYSTEM_ACCOUNTANT)
                .stream().map(this::toItem).toList();
    }

    @Transactional
    public SystemAccountantItem create(CreateSystemAccountant request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException("Email đã được sử dụng: " + request.email());
        }

        String rawPassword = passwordGenerator.generate(12);
        User user = User.builder()
                .username(request.email())
                .email(request.email())
                .fullName(request.fullName())
                .phoneNumber(request.phone())
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .roles(Set.of(UserRole.SYSTEM_ACCOUNTANT))
                .build();
        userRepository.save(user);

        // Tái dùng template "tài khoản mới" — role hiển thị để user biết quyền.
        emailService.sendNewAccountEmail(request.email(), request.email(), rawPassword, "System Accountant");

        log.info("System accountant created: {}", request.email());
        return toItem(user);
    }

    /**
     * Bật/tắt tài khoản. WHY toggle thay vì delete?
     *   Giữ audit trail (ai từng là kế toán). isActive=false → login bị chặn
     *   (loginForWeb check user.getIsActive()) mà không mất lịch sử.
     */
    @Transactional
    public SystemAccountantItem toggleActive(Integer id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
        if (!user.getRoles().contains(UserRole.SYSTEM_ACCOUNTANT)) {
            throw new BusinessException("Tài khoản này không phải kế toán hệ thống.");
        }
        user.setIsActive(!Boolean.TRUE.equals(user.getIsActive()));
        userRepository.save(user);
        return toItem(user);
    }

    private SystemAccountantItem toItem(User u) {
        return new SystemAccountantItem(
                u.getId(), u.getFullName(), u.getEmail(), u.getPhoneNumber(),
                Boolean.TRUE.equals(u.getIsActive()), u.getCreatedAt());
    }
}
