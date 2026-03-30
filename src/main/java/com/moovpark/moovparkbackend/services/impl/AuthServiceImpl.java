package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.AuthService;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * AuthService — xác thực đăng nhập cho Teacher/Parent/Staff.
 *
 * Tổng hợp từ:
 *   - KidsmoovController.Login() — Teacher + Parent login
 *   - AuthController.Login() — Staff + MoovPass login
 *   - KidsmoovController.ResetPassword() — Parent reset password
 *
 * WHY không dùng Spring Security UsernamePasswordAuthenticationToken trực tiếp:
 *   Hệ thống có nhiều "client type" (Teacher, Parent, Staff) nên cần custom logic
 *   để kiểm tra role + profile tương ứng trước khi issue token.
 *   AuthService trả về LoginResult, Controller sẽ issue JWT token.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final StudentRepository studentRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;

    // Constants — tương đương C# const string trong KidsmoovController
    private static final String STATUS_CURRENTLY_STUDYING = "Currently studying";
    private static final String STATUS_DEACTIVATE          = "Deactivate";

    /**
     * Kết quả đăng nhập — record thay thế anonymous object của C#.
     */
    public record LoginResult(
            boolean success,
            String message,
            String errorCode,
            String role,
            Object profile
    ) {
        public static LoginResult ok(String role, Object profile) {
            return new LoginResult(true, "Login successful.", null, role, profile);
        }

        public static LoginResult fail(String message, String errorCode) {
            return new LoginResult(false, message, errorCode, null, null);
        }
    }

    /**
     * Đăng nhập cho Teacher hoặc Parent (app mobile) — KidsmoovController.Login().
     *
     * @param username   username (email)
     * @param rawPassword mật khẩu raw
     * @param clientType "Teacher" | "Parent"
     */
    public LoginResult loginForApp(String username, String rawPassword, String clientType) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getIsActive())) {
            return LoginResult.fail("Incorrect username or your account is inactive.", "INVALID_CREDENTIALS");
        }

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            return LoginResult.fail("Incorrect username or password.", "INVALID_CREDENTIALS");
        }

        return switch (clientType) {
            case "Teacher" -> processTeacherLogin(user);
            case "Parent"  -> processParentLogin(user);
            default -> LoginResult.fail("Invalid clientType. Must be 'Teacher' or 'Parent'.", "INVALID_CLIENT_TYPE");
        };
    }

    /**
     * Đăng nhập cho Staff/MoovPass (web) — AuthController.Login().
     */
    public LoginResult loginForWeb(String username, String rawPassword) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            return LoginResult.fail("Invalid credentials.", "INVALID_CREDENTIALS");
        }

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            return LoginResult.fail("Invalid credentials.", "INVALID_CREDENTIALS");
        }

        // Staff login
        Optional<Staff> staffOpt = staffRepository.findByUserId(user.getId());
        if (staffOpt.isPresent()) {
            Staff staff = staffOpt.get();
            if (!staff.isActive()) {
                return LoginResult.fail("Access denied or staff account inactive.", "ACCESS_DENIED");
            }
            return LoginResult.ok("Staff", new StaffProfile(
                    staff.getId(), staff.getFullName(), staff.getPartnerId()
            ));
        }

        // Partner/Center login
        Optional<Partner> partnerOpt = partnerRepository.findByUserId(user.getId());
        if (partnerOpt.isPresent()) {
            Partner p = partnerOpt.get();
            return LoginResult.ok("MoovPass", new PartnerProfile(
                    p.getId(), p.getCenterName()
            ));
        }

        return LoginResult.fail("Access denied. Unknown role.", "ACCESS_DENIED");
    }

    /**
     * Reset mật khẩu cho Parent — KidsmoovController.ResetPassword() phần Parent.
     */
    @Transactional
    public void resetParentPasswordByEmail(String email) {
        Parent parent = parentRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("No account found with this email."));

        User user = userRepository.findById(parent.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User account not found."));

        String newPassword = passwordGenerator.generate(10);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        // Gửi email async
        String html = """
                <p>Dear Parent,</p>
                <p>Your password has been reset. Here is your new login password:</p>
                <h2 style='color:#127BF9'>%s</h2>
                <p>Please log in and change your password immediately.</p>
                <ul>
                  <li>Username: <b>%s</b></li>
                  <li>Email: <b>%s</b></li>
                </ul>
                """.formatted(newPassword, user.getUsername(), user.getEmail());

        emailService.sendEmail(email, "Password Reset - Parent Account", html);
        log.info("Parent password reset: {}", email);
    }

    /**
     * Reset mật khẩu cho MoovPass Staff/Partner — AuthController.ResetPassword().
     * Gửi link reset URL thay vì mật khẩu trực tiếp.
     */
    @Transactional
    public Optional<String> resetPasswordWithLink(String email, String baseUrl) {
        email = email.trim().toLowerCase();

        // Tìm theo Staff email trước
        Optional<Staff> staffOpt = staffRepository.findAll().stream()
                .filter(s -> email.equals(s.getEmail()))
                .findFirst();
        if (staffOpt.isPresent()) {
            return generateResetLink(staffOpt.get().getUserId(), email, "Staff", baseUrl);
        }

        // Tìm theo Partner email
        Optional<Partner> partnerOpt = partnerRepository.findByEmail(email);
        if (partnerOpt.isPresent()) {
            return generateResetLink(partnerOpt.get().getUserId(), email, "MoovPass", baseUrl);
        }

        return Optional.empty();
    }

    // ──────────────────── Private helpers ────────────────────

    private LoginResult processTeacherLogin(User user) {
        Teacher teacher = teacherRepository.findWithPartnerByUserId(user.getId()).orElse(null);
        if (teacher == null) {
            return LoginResult.fail("No teacher profile found.", "PROFILE_NOT_FOUND");
        }
        if (teacher.getPartner() != null
                && STATUS_DEACTIVATE.equals(teacher.getPartner().getStatus().name())) {
            return LoginResult.fail("Your center has been deactivated.", "CENTER_DEACTIVATED");
        }
        return LoginResult.ok("Teacher", teacher);
    }

    private LoginResult processParentLogin(User user) {
        Parent parent = parentRepository.findWithPartnerByUserId(user.getId()).orElse(null);
        if (parent == null) {
            return LoginResult.fail("No parent profile found.", "PROFILE_NOT_FOUND");
        }
        if (parent.getPartner() != null
                && STATUS_DEACTIVATE.equals(parent.getPartner().getStatus().name())) {
            return LoginResult.fail("Your center has been deactivated.", "CENTER_DEACTIVATED");
        }
        // Kiểm tra có học sinh đang học không
        boolean hasStudying = studentRepository
                .existsByParentIdAndStatus(parent.getId(), STATUS_CURRENTLY_STUDYING);
        if (!hasStudying) {
            return LoginResult.fail("You have no students currently studying.", "NO_ACTIVE_STUDENT");
        }
        return LoginResult.ok("Parent", parent);
    }

    private Optional<String> generateResetLink(String userId, String email,
                                                String role, String baseUrl) {
        String newPassword = passwordGenerator.generate(10);
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return Optional.empty();

        // Lưu password mới
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        // Tạo reset URL — tương đương C# resetUrl
        String resetUrl = baseUrl + "/MoovPass/ConfirmPassWord?userId=" + userId
                + "&newPassword=" + java.net.URLEncoder.encode(newPassword, java.nio.charset.StandardCharsets.UTF_8);

        emailService.sendPasswordResetEmail(email, role, resetUrl, newPassword);
        return Optional.of(resetUrl);
    }

    // ──────────────────── Result payload records ────────────────────
    public record StaffProfile(Integer id, String fullName, Integer partnerId) {}
    public record PartnerProfile(Integer partnerId, String centerName) {}
}
