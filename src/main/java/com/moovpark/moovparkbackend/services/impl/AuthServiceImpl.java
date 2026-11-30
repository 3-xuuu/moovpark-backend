package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.security.TokenClaimsBuilder;
import com.moovpark.moovparkbackend.services.AuthService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final PlanQuotaValidator quotaValidator;

    /**
     * Trạng thái con cho phép phụ huynh đăng nhập app: đang học, và CHỜ GHI DANH (vừa chốt từ lead, còn phải vào app
     * để trả học phí — nếu không thì phụ huynh không có đường nào trả tiền). Đã học xong / đã nghỉ / bảo lưu vẫn bị
     * chặn, trừ khi con đã được chốt kết quả cuối khoá hoặc đang có đề nghị tái tục (L5, xem
     * {@code StudentRepository#existsFormerStudentWithAccess}).
     */
    /** Phụ huynh có tín dụng rút lớp / huỷ lớp trong ngần này tháng vẫn đăng nhập được để dùng tín dụng. */
    private static final int FORMER_PARENT_CREDIT_MONTHS = 12;

    private static final java.util.Set<String> PARENT_LOGIN_STATUSES = java.util.Set.of(
            com.moovpark.moovparkbackend.models.enums.StudentStatus.CURRENTLY_STUDYING,
            com.moovpark.moovparkbackend.models.enums.StudentStatus.PENDING_ENROLLMENT);

    @Override
    @Transactional(readOnly = true)
    public LoginResult loginForApp(String username, String rawPassword, String clientType) {
        User user = resolveAppLoginUser(username);
        if (user == null) {
            return LoginResult.fail("Incorrect username or password.", "INVALID_CREDENTIALS");
        }
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            // Tài khoản tạo hộ chưa kích hoạt (hoặc bị khoá) — FE dựa vào errorCode để gợi ý kích hoạt.
            return LoginResult.fail("Your account is not activated yet.", "INACTIVE_USER");
        }

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            return LoginResult.fail("Incorrect username or password.", "INVALID_CREDENTIALS");
        }

        // WHY route theo clientType: 3 mobile audience (Teacher Kidsmoov,
        // Parent Kidsmoov, Staff MoovPass) đi qua chung endpoint nhưng có lookup
        // domain khác nhau (Teacher/Parent/Staff entity). Switch ở đây thay vì
        // try từng repository — tránh lookup thừa (user là Parent mà query
        // Teacher trước → wasted DB hit) + tránh nhầm vai trò khi 1 user có
        // nhiều profile.
        String ct = clientType == null ? "" : clientType.trim();

        if ("Staff".equalsIgnoreCase(ct)) {
            return processStaffAppLogin(user);
        }

        if ("Teacher".equalsIgnoreCase(ct)) {
            return teacherRepository.findWithRootTenantByUserId(user.getId())
                    .map(t -> processTeacherLogin(user, t))
                    .orElseGet(() -> LoginResult.fail("User profile not found.", "PROFILE_NOT_FOUND"));
        }

        if ("Parent".equalsIgnoreCase(ct)) {
            return parentRepository.findWithPartnerByUserId(user.getId())
                    .map(p -> processParentLogin(user, p))
                    .orElseGet(() -> LoginResult.fail("User profile not found.", "PROFILE_NOT_FOUND"));
        }

        // WHY fallback: BE cũ không validate clientType ở service → mobile có
        // thể truyền rỗng/sai. Giữ behavior cũ: thử Teacher → Parent → fail.
        Optional<Teacher> teacherOpt = teacherRepository.findWithRootTenantByUserId(user.getId());
        if (teacherOpt.isPresent())
            return processTeacherLogin(user, teacherOpt.get());

        Optional<Parent> parentOpt = parentRepository.findWithPartnerByUserId(user.getId());
        if (parentOpt.isPresent())
            return processParentLogin(user, parentOpt.get());

        return LoginResult.fail("User profile not found.", "PROFILE_NOT_FOUND");
    }

    /**
     * Tra user theo username; PH không email (đợt A) có username = SĐT E.164 ("84901234567")
     * nhưng gõ "0901234567" / "+84 901..." → thử các dạng chuẩn hoá (chỉ khi chuỗi nhìn giống
     * SĐT, tối đa ~15 query, chỉ ở nhánh không tìm thấy).
     */
    private volatile String dummyPasswordHash;

    /** Hash giả cùng thuật toán với mật khẩu thật, tạo một lần — chỉ để cân bằng thời gian khi không có tài khoản. */
    private String dummyPasswordHash() {
        String hash = dummyPasswordHash;
        if (hash == null) {
            hash = passwordEncoder.encode(java.util.UUID.randomUUID().toString());
            dummyPasswordHash = hash;
        }
        return hash;
    }

    private User resolveAppLoginUser(String username) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user != null) return user;
        for (String candidate : com.moovpark.moovparkbackend.utils.PhoneCanonicalizer.loginCandidates(username)) {
            user = userRepository.findByUsername(candidate).orElse(null);
            if (user != null) return user;
        }
        return null;
    }

    /**
     * [APP] Staff/Gate Scanner login flow — chỉ accessible qua /api/auth/app/login.
     *
     * WHY tách method: Staff login khác Teacher/Parent ở chỗ KHÔNG check active
     * student (Parent) hoặc partner active (Teacher) — Staff thuộc Partner trực
     * tiếp, chỉ cần `staff.isActive`. Cùng response shape với processStaffLogin
     * trong loginForWeb nhưng KHÔNG block GATE_SCANNER (mobile là kênh hợp lệ).
     */
    private LoginResult processStaffAppLogin(User user) {
        Optional<Staff> staffOpt = staffRepository.findByUserId(user.getId());
        if (staffOpt.isEmpty()) {
            return LoginResult.fail("Staff profile not found.", "PROFILE_NOT_FOUND");
        }
        Staff staff = staffOpt.get();
        if (!staff.isActive()) {
            return LoginResult.fail("Staff account inactive.", "ACCOUNT_DEACTIVATED");
        }

        Map<String, Object> claims = claimsBuilder.buildClaims(user);
        String token = jwtService.generateAccessToken(user, claims);
        String refreshToken = jwtService.generateRefreshToken(user);
        AuthProfile profile = new AuthProfile(
                staff.getId(), user.getUsername(), user.getEmail(), user.getFullName(),
                staff.getPartnerId(), staff.getRole().name(), staff.getPartner() != null ? staff.getPartner().getPlanName() : "TRIAL");
        return LoginResult.ok(token, refreshToken, "Staff", profile);
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResult loginForWeb(String username, String rawPassword) {
        User user = userRepository.findByUsername(username).orElse(null);
        boolean usable = user != null && Boolean.TRUE.equals(user.getIsActive());

        // Chống dò tài khoản: tài khoản không tồn tại/bị khoá và sai mật khẩu phải cho CÙNG mã lỗi, cùng thông điệp
        // và cùng thời gian xử lý. Nhánh không có tài khoản vẫn chạy bcrypt (hash giả) để không lộ qua độ trễ.
        boolean passwordOk = passwordEncoder.matches(rawPassword, usable ? user.getPassword() : dummyPasswordHash());
        if (!usable || !passwordOk) {
            return LoginResult.fail("Invalid credentials.", "INVALID_CREDENTIALS");
        }

        // === 1. SYSTEM_ADMIN: user có SYSTEM_ADMIN role nhưng KHÔNG có Partner/Staff profile ===
        if (user.getRoles().contains(UserRole.SYSTEM_ADMIN)) {
            boolean isPartner = partnerRepository.findByUserId(user.getId()).isPresent();
            boolean isStaff = staffRepository.findByUserId(user.getId()).isPresent();
            if (!isPartner && !isStaff) {
                Map<String, Object> claims = claimsBuilder.buildClaims(user);
                String token = jwtService.generateAccessToken(user, claims);
                String refreshToken = jwtService.generateRefreshToken(user);
                AuthProfile profile = new AuthProfile(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(), null, null, null);
                return LoginResult.ok(token, refreshToken, "SystemAdmin", profile);
            }
        }

        // === 1b. SYSTEM_ACCOUNTANT: kế toán hệ thống MoovPark (user thuần, không Partner/Staff) ===
        if (user.getRoles().contains(UserRole.SYSTEM_ACCOUNTANT)) {
            Map<String, Object> claims = claimsBuilder.buildClaims(user);
            String token = jwtService.generateAccessToken(user, claims);
            String refreshToken = jwtService.generateRefreshToken(user);
            AuthProfile profile = new AuthProfile(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(), null, null, null);
            return LoginResult.ok(token, refreshToken, "SystemAccountant", profile);
        }

        // === 1c. SYSTEM_SALES: sales hệ thống MoovPark (user thuần, không Partner/Staff) ===
        if (user.getRoles().contains(UserRole.SYSTEM_SALES)) {
            Map<String, Object> claims = claimsBuilder.buildClaims(user);
            String token = jwtService.generateAccessToken(user, claims);
            String refreshToken = jwtService.generateRefreshToken(user);
            AuthProfile profile = new AuthProfile(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(), null, null, null);
            return LoginResult.ok(token, refreshToken, "SystemSales", profile);
        }

        // === 1d. SYSTEM_MARKETING: marketing hệ thống MoovPark (user thuần, không Partner/Staff) ===
        if (user.getRoles().contains(UserRole.SYSTEM_MARKETING)) {
            Map<String, Object> claims = claimsBuilder.buildClaims(user);
            String token = jwtService.generateAccessToken(user, claims);
            String refreshToken = jwtService.generateRefreshToken(user);
            AuthProfile profile = new AuthProfile(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(), null, null, null);
            return LoginResult.ok(token, refreshToken, "SystemMarketing", profile);
        }

        // === 2. STAFF: nhân viên trong Partner (RECEPTION, ACADEMIC, SALES, ACCOUNTANT login Web) ===
        Optional<Staff> staffOpt = staffRepository.findByUserId(user.getId());
        if (staffOpt.isPresent()) {
            Staff staff = staffOpt.get();
            if (!staff.isActive()) {
                return LoginResult.fail("Staff account inactive.", "ACCOUNT_DEACTIVATED");
            }
            
            // GATE_SCANNER chỉ được login App
            if (staff.getRole() == StaffRole.GATE_SCANNER) {
                return LoginResult.fail("Tài khoản Gate Scanner không đăng nhập web admin. Vui lòng dùng Staff web hoặc ứng dụng di động.", "RESTRICTED_ROLE");
            }

            // CASHIER chỉ làm việc ở quầy thu điểm: gói không có tính năng Điểm thì không có gì để làm,
            // chặn từ lúc đăng nhập thay vì cho vào rồi mọi thao tác báo lỗi.
            if (staff.getRole() == StaffRole.CASHIER
                    && !quotaValidator.isFeatureAllowed(PlanFeature.POINTS, staff.getPartnerId())) {
                return LoginResult.fail("Gói hiện tại không có tính năng Ví điểm nên tài khoản thu ngân chưa đăng nhập được. Vui lòng liên hệ chủ đơn vị để nâng gói.",
                        "PLAN_FEATURE_UNAVAILABLE");
            }

            Map<String, Object> claims = claimsBuilder.buildClaims(user);
            String token = jwtService.generateAccessToken(user, claims);
            String refreshToken = jwtService.generateRefreshToken(user);
            AuthProfile profile = new AuthProfile(staff.getId(), user.getUsername(), user.getEmail(), user.getFullName(), staff.getPartnerId(), staff.getRole().name(), staff.getPartner() != null ? staff.getPartner().getPlanName() : "TRIAL");
            return LoginResult.ok(token, refreshToken, "Staff", profile);
        }

        // === 3. CENTER / PARTNER / COMPLEX: đối tác ===
        Optional<Partner> partnerOpt = partnerRepository.findByUserId(user.getId());
        if (partnerOpt.isPresent()) {
            Partner p = partnerOpt.get();
            
            // WHY: Chỉ cho phép login nếu Partner đã được ACTIVATE hoặc APPROVED.
            // PENDING (chờ duyệt), REJECTED, SUSPENDED, INACTIVE đều bị chặn.
            if (p.getStatus() != PartnerStatus.ACTIVATE && p.getStatus() != PartnerStatus.APPROVED) {
                String errorMsg = switch (p.getStatus()) {
                    case PENDING -> "Your account is pending approval.";
                    case REJECTED -> "Your registration has been rejected.";
                    case SUSPENDED -> "Your organization has been suspended.";
                    case INACTIVE -> "Your organization has been deactivated.";
                    default -> "Access denied. Your account is not in an active state.";
                };
                return LoginResult.fail(errorMsg, "PARTNER_NOT_ACTIVE");
            }

            Map<String, Object> claims = claimsBuilder.buildClaims(user);
            String token = jwtService.generateAccessToken(user, claims);
            String refreshToken = jwtService.generateRefreshToken(user);
            
            String role;
            if (p.getType() == PartnerType.CENTER) {
                role = "Center";
            } else if (p.getType() == PartnerType.COMPLEX) {
                role = "Complex";
            } else {
                role = "Partner";
            }
            
            AuthProfile profile = new AuthProfile(p.getId(), user.getUsername(), user.getEmail(), p.getName(), p.getId(), null, p.getPlanName() != null ? p.getPlanName() : "TRIAL");
            return LoginResult.ok(token, refreshToken, role, profile);
        }

        return LoginResult.fail("Access denied. Unknown role.", "UNKNOWN_ROLE");
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResult loginForAcademy(String username, String rawPassword) {
        LoginResult webResult = loginForWeb(username, rawPassword);
        if (webResult.success()) return webResult;

        // Gate Scanner bị loginForWeb chặn CÓ CHỦ ĐÍCH (kênh admin không dành cho
        // họ) — nhưng Academy là kênh đào tạo, mọi role kể cả Gate Scanner đều cần
        // vào được. processStaffAppLogin (qua loginForApp) không có chặn đó.
        if ("RESTRICTED_ROLE".equals(webResult.errorCode())) {
            return loginForApp(username, rawPassword, "Staff");
        }

        // Không khớp System*/Staff/Partner nào → thử Teacher/Parent. clientType
        // rỗng để loginForApp tự thử lần lượt Teacher rồi Parent (xem nhánh
        // fallback trong loginForApp).
        if ("UNKNOWN_ROLE".equals(webResult.errorCode())) {
            return loginForApp(username, rawPassword, "");
        }

        // Sai mật khẩu / tài khoản khoá / partner chưa active: đúng là chặn thật,
        // retry qua đường khác cũng ra cùng kết quả — trả nguyên lỗi gốc.
        return webResult;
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
        user.revokeIssuedTokens(); // đổi mật khẩu = đăng xuất mọi phiên cũ
        userRepository.save(user);
    }

    @org.springframework.beans.factory.annotation.Value("${app.auth.parent-reset-url:https://family.moovpark.com/reset-password}")
    private String parentResetUrl = "https://family.moovpark.com/reset-password";

    @org.springframework.beans.factory.annotation.Value("${app.auth.teacher-reset-url:https://teacher.moovpark.com/reset-password}")
    private String teacherResetUrl = "https://teacher.moovpark.com/reset-password";

    @Override
    @Transactional
    public void requestTeacherPasswordReset(String email) {
        teacherRepository.findByEmail(email).ifPresent(teacher ->
                sendAppResetLink(teacher.getUserId(), email, "Teacher", teacherResetUrl));
    }

    @Override
    @Transactional
    public void requestParentPasswordReset(String email) {
        parentRepository.findByEmail(email).ifPresent(parent ->
                sendAppResetLink(parent.getUserId(), email, "Parent", parentResetUrl));
    }

    /** Link một lần, không chứa mật khẩu; im lặng nếu user không tồn tại (không lộ tài khoản). */
    private void sendAppResetLink(Integer userId, String email, String role, String resetUrl) {
        User user = userId == null ? null : userRepository.findById(userId).orElse(null);
        if (user == null) return;
        String token = jwtService.generatePasswordResetLinkToken(userId.toString(), passwordFingerprint(user));
        String link = resetUrl + "?token=" + token;
        emailService.sendEmail(email, "Reset your MoovPark password",
                EmailLayout.wrap("Password reset",
                        EmailLayout.p("Dear " + role + ",")
                                + EmailLayout.p("We received a request to reset your account password. Click the button "
                                        + "below to choose a new password. The link works once and expires in 30 minutes.")
                                + EmailLayout.button(link, "Choose a new password")
                                + EmailLayout.small("If you did not request this, you can safely ignore this email: "
                                        + "your password stays unchanged.")
                                + EmailLayout.signature()));
    }

    @org.springframework.beans.factory.annotation.Value("${app.auth.admin-set-password-url:https://admin.moovpark.com/auth/set-password}")
    private String adminSetPasswordUrl = "https://admin.moovpark.com/auth/set-password";

    @Override
    public void sendAccountSetupLink(User user, String role) {
        if (user == null || user.getEmail() == null) return;
        String token = jwtService.generateAccountSetupToken(user.getId().toString(), passwordFingerprint(user));
        emailService.sendAccountSetupEmail(user.getEmail(), role, adminSetPasswordUrl + "?token=" + token);
    }

    @Override
    @Transactional
    public boolean resetPasswordWithToken(String token, String newPassword) {
        try {
            String type = jwtService.extractClaim(token, claims -> claims.get("type", String.class));
            if (!"reset_password_link".equals(type)) return false;
            Integer userId = Integer.parseInt(jwtService.extractUsername(token));
            String issuedFor = jwtService.extractClaim(token, claims -> claims.get("pwv", String.class));
            User user = userRepository.findById(userId).orElse(null);
            // Vân tay phải còn khớp: link đã dùng (hoặc mật khẩu đã đổi bằng cách khác) thì không dùng lại được.
            if (user == null || issuedFor == null || !issuedFor.equals(passwordFingerprint(user))) return false;
            user.setPassword(passwordEncoder.encode(newPassword));
            user.revokeIssuedTokens();
            userRepository.save(user);
            return true;
        } catch (Exception e) {
            log.warn("Invalid or expired reset token: {}", e.getMessage());
            return false;
        }
    }

    @Override
    @Transactional
    public Optional<String> resetPasswordWithLink(String email, String baseUrl) {
        email = email.trim().toLowerCase();

        Optional<Staff> staffOpt = staffRepository.findByEmail(email);
        if (staffOpt.isPresent()) {
            return generateResetLink(staffOpt.get().getUserId(), email, "Staff", baseUrl);
        }

        Optional<Partner> partnerOpt = partnerRepository.findByEmail(email);
        if (partnerOpt.isPresent()) {
            return generateResetLink(partnerOpt.get().getUserId(), email, "Partner", baseUrl);
        }

        // Tài khoản hệ thống (SYSTEM_ADMIN/SALES/ACCOUNTANT/MARKETING) KHÔNG có dòng Staff hay Partner — chỉ có
        // users + user_roles. Trước đây hai nhánh trên bỏ sót họ nên "quên mật khẩu" im lặng không gửi mail.
        // Chỉ nhận user còn hoạt động và thật sự mang role SYSTEM_*: không mở rộng cho Teacher/Parent
        // (đi đường /reset-password riêng) hay user vô chủ.
        Optional<User> systemUser = userRepository.findByEmail(email)
                .filter(User::isEnabled)
                .filter(u -> u.getRoles().stream().anyMatch(r -> r.name().startsWith("SYSTEM_")));
        if (systemUser.isPresent()) {
            return generateResetLink(systemUser.get().getId(), email, "Team member", baseUrl);
        }

        return Optional.empty();
    }

    @Override
    @Transactional
    public boolean confirmResetPassword(String token) {
        try {
            String type = jwtService.extractClaim(token, claims -> claims.get("type", String.class));
            if (!"reset_password".equals(type))
                return false;

            String subject = jwtService.extractUsername(token);
            Integer userId = Integer.parseInt(subject);
            String newPassword = jwtService.extractClaim(token, claims -> claims.get("newPassword", String.class));
            String issuedFor = jwtService.extractClaim(token, claims -> claims.get("pwv", String.class));

            User user = userRepository.findById(userId).orElse(null);
            if (user == null)
                return false;

            // Dùng một lần: token gắn vân tay của mật khẩu LÚC CẤP. Sau khi link được dùng (hoặc mật khẩu đổi bằng
            // cách khác) vân tay không còn khớp → link cũ không dùng lại được trong 5 phút TTL.
            if (issuedFor == null || !issuedFor.equals(passwordFingerprint(user)))
                return false;

            user.setPassword(passwordEncoder.encode(newPassword));
            user.revokeIssuedTokens();
            userRepository.save(user);
            return true;
        } catch (Exception e) {
            log.warn("Invalid or expired reset token: {}", e.getMessage());
            return false;
        }
    }

    /** Vân tay (SHA-256, hex) của hash mật khẩu hiện tại — đổi mật khẩu thì vân tay đổi. Không chứa mật khẩu. */
    private static String passwordFingerprint(User user) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(user.getPassword().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private Optional<String> generateResetLink(Integer userId, String email, String role, String baseUrl) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null)
            return Optional.empty();

        String newPassword = passwordGenerator.generate(10);
        String token = jwtService.generatePasswordResetToken(userId.toString(), newPassword, passwordFingerprint(user));

        String resetUrl = baseUrl + "/auth/confirm-reset?token=" + token;

        String body = EmailLayout.p("Dear " + EmailLayout.esc(role) + ",")
                + EmailLayout.p("We received a request to reset your account password. Click the button "
                        + "below to confirm the reset:")
                + EmailLayout.button(resetUrl, "Reset my password")
                + EmailLayout.table("New password", EmailLayout.esc(newPassword))
                + EmailLayout.small("If you did not request this, you can safely ignore this email — your "
                        + "password stays unchanged until the link is used.")
                + EmailLayout.signature();

        emailService.sendEmail(email, "Reset your MoovPark password",
                EmailLayout.wrap("Password reset request", body));
        return Optional.of(resetUrl);
    }

    private LoginResult processTeacherLogin(User user, Teacher teacher) {
        // WHY rootTenant (sau V20260514): teacher.partner cu = leaf zone; gio
        // rootTenant LUON la Complex/Center -> check INACTIVE o cap root la dung.
        if (teacher.getRootTenant() != null && teacher.getRootTenant().getStatus() == PartnerStatus.INACTIVE) {
            return LoginResult.fail("Your organization has been deactivated.", "PARTNER_INACTIVE");
        }
        Map<String, Object> claims = claimsBuilder.buildClaims(user);
        String token = jwtService.generateAccessToken(user, claims);
        String refreshToken = jwtService.generateRefreshToken(user);
        // Profile.partnerId = root tenant id (xem AppTeacherController toTeacherDto comment).
        AuthProfile profile = new AuthProfile(teacher.getId(), user.getUsername(), user.getEmail(), teacher.getFullName(), teacher.getRootTenantId(), null, null);
        return LoginResult.ok(token, refreshToken, "Teacher", profile);
    }

    private LoginResult processParentLogin(User user, Parent parent) {
        if (parent.getPartner() != null && parent.getPartner().getStatus() == PartnerStatus.INACTIVE) {
            return LoginResult.fail("Your organization has been deactivated.", "PARTNER_INACTIVE");
        }

        boolean hasStudying = studentRepository.existsByParentIdAndStatusIn(parent.getId(), PARENT_LOGIN_STATUSES)
                // L5: phụ huynh cũ vẫn vào được để xem kết quả / chứng chỉ và nhận đề nghị học tiếp.
                || studentRepository.existsFormerStudentWithAccess(parent.getId(), java.time.LocalDateTime.now(),
                        java.time.LocalDateTime.now().minusMonths(FORMER_PARENT_CREDIT_MONTHS));
        if (!hasStudying) {
            return LoginResult.fail("No students currently studying.", "NO_ACTIVE_STUDENTS");
        }

        Map<String, Object> claims = claimsBuilder.buildClaims(user);
        String token = jwtService.generateAccessToken(user, claims);
        String refreshToken = jwtService.generateRefreshToken(user);
        AuthProfile profile = new AuthProfile(parent.getId(), user.getUsername(), user.getEmail(), parent.getFullName(), parent.getPartnerId(), null, null);
        return LoginResult.ok(token, refreshToken, "Parent", profile);
    }
}
