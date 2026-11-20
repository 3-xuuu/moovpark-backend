package com.moovpark.moovparkbackend.services;

public interface TalentAuthService {

    /** Sinh OTP 6 số, gửi email. Cooldown 60s/email chống spam. */
    void requestOtp(String email);

    /** Verify OTP; tạo TalentProfile nếu ứng viên login lần đầu (chưa từng apply job). */
    TalentAuthResult verifyOtp(String email, String code);

    /**
     * Kiểm mã OTP (đúng, chưa dùng, chưa hết hạn, chưa quá số lần nhập) mà CHƯA tiêu mã — cho đăng nhập nhà tuyển dụng
     * Lite: mã đúng nhưng email chưa có tổ chức thì vẫn dùng lại được để đăng ký. Mã sai thì tăng số lần nhập.
     */
    void checkOtp(String email, String code);

    /** Tiêu mã OTP mới nhất của email (sau {@link #checkOtp}). */
    void consumeOtp(String email);

    record TalentAuthResult(
            String accessToken,
            Integer profileId,
            String email,
            String fullName,
            boolean profileComplete) {
    }
}
