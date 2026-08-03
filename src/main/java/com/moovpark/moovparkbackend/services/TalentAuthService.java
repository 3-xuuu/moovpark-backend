package com.moovpark.moovparkbackend.services;

public interface TalentAuthService {

    /** Sinh OTP 6 số, gửi email. Cooldown 60s/email chống spam. */
    void requestOtp(String email);

    /** Verify OTP; tạo TalentProfile nếu ứng viên login lần đầu (chưa từng apply job). */
    TalentAuthResult verifyOtp(String email, String code);

    record TalentAuthResult(
            String accessToken,
            Integer profileId,
            String email,
            String fullName,
            boolean profileComplete) {
    }
}
