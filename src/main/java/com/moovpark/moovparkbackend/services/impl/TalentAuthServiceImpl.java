package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.TalentOtpCode;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.repositories.TalentOtpCodeRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.TalentAuthService;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class TalentAuthServiceImpl implements TalentAuthService {

    private static final SecureRandom RNG = new SecureRandom();
    private static final int OTP_TTL_MINUTES = 10;
    private static final int RESEND_COOLDOWN_SECONDS = 60;
    private static final int MAX_VERIFY_ATTEMPTS = 5;

    private final TalentOtpCodeRepository otpCodeRepository;
    private final TalentProfileRepository talentProfileRepository;
    private final EmailService emailService;
    private final JwtService jwtService;

    @Override
    @Transactional
    public void requestOtp(String rawEmail) {
        String email = normalize(rawEmail);

        // Cooldown: chặn spam bấm "gửi lại" liên tục — không tiết lộ khác biệt
        // giữa email tồn tại/chưa từng thấy (OTP request luôn tạo mã mới).
        otpCodeRepository
                .findTopByEmailAndCreatedAtAfterOrderByCreatedAtDesc(
                        email, LocalDateTime.now().minusSeconds(RESEND_COOLDOWN_SECONDS))
                .ifPresent(recent -> {
                    throw new BusinessException("Please wait before requesting another code.");
                });

        String code = String.format("%06d", RNG.nextInt(1_000_000));
        TalentOtpCode otp = TalentOtpCode.builder()
                .email(email)
                .code(code)
                .expiresAt(LocalDateTime.now().plusMinutes(OTP_TTL_MINUTES))
                .attemptCount(0)
                .build();
        otpCodeRepository.save(otp);

        emailService.sendEmail(email, "Your Moov Network login code",
                EmailLayout.wrap("Your login code",
                        EmailLayout.p("Use the code below to sign in to Moov Network:")
                                + "<p style=\"margin:0 0 18px;font-size:34px;font-weight:700;letter-spacing:8px;"
                                        + "color:#0b1f3a;background-color:#fafafa;border:1px solid #e5e7eb;"
                                        + "padding:18px;text-align:center\">" + code + "</p>"
                                + EmailLayout.callout("This code expires in <strong>" + OTP_TTL_MINUTES
                                        + " minutes</strong> and can only be used once.")
                                + EmailLayout.small("If you did not request this code, you can safely ignore "
                                        + "this email.")));
        // Không in email rõ vào log (dữ liệu cá nhân, TALENT_PLAN B11): chỉ đủ để đối chiếu khi hỗ trợ.
        log.info("Talent OTP issued for email={}", maskEmail(email));
    }

    @Override
    // Như checkOtp: mã sai ném BusinessException nhưng lần đếm attemptCount vẫn phải được commit.
    @Transactional(noRollbackFor = BusinessException.class)
    public TalentAuthResult verifyOtp(String rawEmail, String rawCode) {
        String email = normalize(rawEmail);
        TalentOtpCode otp = validOtp(email, rawCode);

        otp.setConsumedAt(LocalDateTime.now());
        otpCodeRepository.save(otp);

        var existingProfile = talentProfileRepository.findByEmail(email);
        boolean existed = existingProfile.isPresent();
        TalentProfile profile = existingProfile
                .orElseGet(() -> talentProfileRepository.save(
                        TalentProfile.builder()
                                .email(email)
                                // Placeholder — ứng viên hoàn thiện ở /me/profile ngay sau lần
                                // đăng nhập đầu tiên. fullName NOT NULL nên cần giá trị tạm.
                                .fullName(email.substring(0, email.indexOf('@')))
                                .build()));

        Map<String, Object> claims = Map.of(
                "role", "TALENT",
                "userType", "TALENT",
                "profileId", profile.getId(),
                "email", profile.getEmail());
        String accessToken = jwtService.generateTokenForSubject(profile.getEmail(), claims);

        log.info("Talent login successful: profileId={}, email={}, newProfile={}",
                profile.getId(), maskEmail(email), !existed);

        // WHY isComplete() thay vì `existed`: profile "đã tồn tại" không có nghĩa là
        // đủ để nộp đơn — ứng viên login lần đầu rồi bỏ dở ở /me/profile vẫn có row
        // TalentProfile (existed=true) nhưng chưa có SĐT/CV. FE dùng cờ này để biết
        // có cần đẩy sang trang hồ sơ trước khi apply hay không.
        return new TalentAuthResult(accessToken, profile.getId(), profile.getEmail(),
                profile.getFullName(), profile.isComplete());
    }

    @Override
    // Mã sai phải giữ được lần tăng attemptCount dù ném lỗi: không rollback vì BusinessException.
    @Transactional(noRollbackFor = BusinessException.class)
    public void checkOtp(String rawEmail, String rawCode) {
        validOtp(normalize(rawEmail), rawCode);
    }

    @Override
    @Transactional
    public void consumeOtp(String rawEmail) {
        otpCodeRepository.findTopByEmailOrderByCreatedAtDesc(normalize(rawEmail)).ifPresent(otp -> {
            otp.setConsumedAt(LocalDateTime.now());
            otpCodeRepository.save(otp);
        });
    }

    /** Mã mới nhất của email phải khớp, chưa dùng, chưa hết hạn, chưa quá số lần nhập. Không tiêu mã. */
    private TalentOtpCode validOtp(String email, String rawCode) {
        String code = rawCode == null ? "" : rawCode.trim();

        TalentOtpCode otp = otpCodeRepository.findTopByEmailOrderByCreatedAtDesc(email)
                .orElseThrow(() -> new BusinessException("No login code found for this email. Request a new one."));

        if (otp.getConsumedAt() != null) {
            throw new BusinessException("This code was already used. Request a new one.");
        }
        if (otp.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException("This code has expired. Request a new one.");
        }
        if (otp.getAttemptCount() >= MAX_VERIFY_ATTEMPTS) {
            throw new BusinessException("Too many attempts. Request a new code.");
        }
        if (!otp.getCode().equals(code)) {
            otp.setAttemptCount(otp.getAttemptCount() + 1);
            otpCodeRepository.save(otp);
            throw new BusinessException("Incorrect code.");
        }

        return otp;
    }

    private String normalize(String email) {
        if (email == null || email.isBlank()) {
            throw new BusinessException("Email is required.");
        }
        return email.trim().toLowerCase();
    }

    /** {@code lan@sao-mai.vn} → {@code l***@sao-mai.vn} (mirror CrmContactService.maskEmail). */
    public static String maskEmail(String email) {
        if (email == null) return null;
        int at = email.indexOf('@');
        if (at <= 0) return "***";
        return email.charAt(0) + "***" + email.substring(at);
    }
}
