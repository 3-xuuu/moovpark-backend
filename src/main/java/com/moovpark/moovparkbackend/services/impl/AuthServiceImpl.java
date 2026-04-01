package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.AuthService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.security.TokenClaimsBuilder;
import java.util.Map;
import java.util.Optional;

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
    private final JwtService jwtService;
    private final TokenClaimsBuilder claimsBuilder;

    private static final String STATUS_CURRENTLY_STUDYING = "Currently studying";
    private static final String STATUS_DEACTIVATE = "Deactivate";

    @Override
    public LoginResult loginForApp(String username, String rawPassword, String deviceToken) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getIsActive())) {
            return LoginResult.fail("Incorrect username or your account is inactive.", "INACTIVE_USER");
        }

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            return LoginResult.fail("Incorrect username or password.", "INVALID_CREDENTIALS");
        }

        // Check teacher first then parent based on some logic or the user profile
        Optional<Teacher> teacherOpt = teacherRepository.findWithPartnerByUserId(user.getId());
        if (teacherOpt.isPresent())
            return processTeacherLogin(user, teacherOpt.get());

        Optional<Parent> parentOpt = parentRepository.findWithPartnerByUserId(user.getId());
        if (parentOpt.isPresent())
            return processParentLogin(user, parentOpt.get());

        return LoginResult.fail("User profile not found.", "PROFILE_NOT_FOUND");
    }

    @Override
    public LoginResult loginForWeb(String username, String rawPassword) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            return LoginResult.fail("Invalid credentials.", "USER_NOT_FOUND");
        }

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            return LoginResult.fail("Invalid credentials.", "INVALID_PASSWORD");
        }

        // Staff login
        Optional<Staff> staffOpt = staffRepository.findByUserId(user.getId());
        if (staffOpt.isPresent()) {
            Staff staff = staffOpt.get();
            if (!staff.isActive()) {
                return LoginResult.fail("Access denied or staff account inactive.", "ACCOUNT_DEACTIVATED");
            }
            Map<String, Object> claims = claimsBuilder.buildClaims(user);
            String token = jwtService.generateAccessToken(user, claims);
            return LoginResult.ok(token, "Staff", staff);
        }

        // Partner/Center login
        Optional<Partner> partnerOpt = partnerRepository.findByUserId(user.getId());
        if (partnerOpt.isPresent()) {
            Partner p = partnerOpt.get();
            Map<String, Object> claims = claimsBuilder.buildClaims(user);
            String token = jwtService.generateAccessToken(user, claims);
            return LoginResult.ok(token, "Center", p);
        }

        return LoginResult.fail("Access denied. Unknown role.", "UNKNOWN_ROLE");
    }

    @Override
    @Transactional
    public void changePassword(String username, String currentPassword, String newPassword) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalStateException("Current password mismatch");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void resetTeacherPasswordByEmail(String email) {
        Teacher teacher = teacherRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("No teacher account found with this email."));

        User user = userRepository.findById(teacher.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User account not found."));

        String newPassword = passwordGenerator.generate(10);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        String html = "<p>Your password has been reset to: <b>" + newPassword + "</b></p>";
        emailService.sendEmail(email, "Password Reset - Teacher Account", html);
    }

    @Override
    @Transactional
    public void resetParentPasswordByEmail(String email) {
        Parent parent = parentRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("No parent account found with this email."));

        User user = userRepository.findById(parent.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User account not found."));

        String newPassword = passwordGenerator.generate(10);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        String html = "<p>Your password has been reset to: <b>" + newPassword + "</b></p>";
        emailService.sendEmail(email, "Password Reset - Parent Account", html);
    }

    @Override
    @Transactional
    public Optional<String> resetPasswordWithLink(String email, String baseUrl) {
        email = email.trim().toLowerCase();

        // Tìm theo Staff email trước — dùng findByEmail thay vì findAll() để tránh N+1
        Optional<Staff> staffOpt = staffRepository.findByEmail(email);
        if (staffOpt.isPresent()) {
            return generateResetLink(staffOpt.get().getUserId(), email, "Staff", baseUrl);
        }

        // Tìm theo Partner email
        Optional<Partner> partnerOpt = partnerRepository.findByEmail(email);
        if (partnerOpt.isPresent()) {
            return generateResetLink(partnerOpt.get().getUserId(), email, "MoovPass", baseUrl);
        }

        // Email không tìm thấy — vẫn trả Optional.empty() (không lộ thông tin)
        return Optional.empty();
    }

    @Override
    @Transactional
    public boolean confirmResetPassword(String token) {
        try {
            String type = jwtService.extractClaim(token, claims -> claims.get("type", String.class));
            if (!"reset_password".equals(type)) return false;

            String userId = jwtService.extractUsername(token);
            String newPassword = jwtService.extractClaim(token, claims -> claims.get("newPassword", String.class));

            User user = userRepository.findById(userId).orElse(null);
            if (user == null) return false;

            user.setPassword(passwordEncoder.encode(newPassword));
            userRepository.save(user);
            return true;
        } catch (Exception e) {
            log.warn("Invalid or expired reset token: {}", e.getMessage());
            return false;
        }
    }

    // ──────────────────── Private helpers ────────────────────

    /**
     * Sinh mật khẩu mới, cập nhật DB, gửi email chứa link reset + mật khẩu mới.
     * Tương đương C# AuthController.ResetPassword() flow:
     *   GenerateSecurePassword() → IdentityToken → buildResetUrl → SendEmail
     */
    private Optional<String> generateResetLink(String userId, String email, String role, String baseUrl) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return Optional.empty();

        String newPassword = passwordGenerator.generate(10);
        String token = jwtService.generatePasswordResetToken(userId, newPassword);

        // Build reset URL (tương đương C# resetUrl với token)
        String resetUrl = baseUrl + "/MoovPass/ConfirmPassWord?token=" + token;

        // HTML email tương đương .NET template
        String html = "<p>Dear " + role + ",</p>"
                + "<p>We received a request to reset your account password.</p>"
                + "<p>Click the link below to reset it automatically:</p>"
                + "<p><a href='" + resetUrl + "' style='color:#127BF9'>Reset My Password</a></p>"
                + "<p><strong>New Password:</strong> <b>" + newPassword + "</b></p>"
                + "<p><strong>Note:</strong> This link is valid for <b>5 minutes</b> only.</p>"
                + "<p>If you did not request this, please ignore this email.</p>"
                + "<br><p>Best regards,<br>The Support Team</p>";

        emailService.sendEmail(email, "Reset Your Password", html);
        log.info("Password reset link sent to: {} (role: {})", email, role);
        return Optional.of(resetUrl);
    }

    private LoginResult processTeacherLogin(User user, Teacher teacher) {
        if (teacher.getPartner() != null
                && STATUS_DEACTIVATE.equals(teacher.getPartner().getStatus().name())) {
            return LoginResult.fail("Your center has been deactivated.", "CENTER_DEACTIVATED");
        }
        Map<String, Object> claims = claimsBuilder.buildClaims(user);
        String token = jwtService.generateAccessToken(user, claims);
        return LoginResult.ok(token, "Teacher", teacher);
    }

    private LoginResult processParentLogin(User user, Parent parent) {
        if (parent.getPartner() != null
                && STATUS_DEACTIVATE.equals(parent.getPartner().getStatus().name())) {
            return LoginResult.fail("Your center has been deactivated.", "CENTER_DEACTIVATED");
        }

        boolean hasStudying = studentRepository.existsByParentIdAndStatus(parent.getId(), STATUS_CURRENTLY_STUDYING);
        if (!hasStudying) {
            return LoginResult.fail("You have no students currently studying.", "NO_ACTIVE_STUDENTS");
        }

        Map<String, Object> claims = claimsBuilder.buildClaims(user);
        String token = jwtService.generateAccessToken(user, claims);
        return LoginResult.ok(token, "Parent", parent);
    }
}
