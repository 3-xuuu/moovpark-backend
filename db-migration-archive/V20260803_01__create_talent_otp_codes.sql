-- ============================================================================
-- Candidate login (OTP) — talent.moovpark.com/login.
--
-- WHY bang rieng thay vi cot tren talent_profiles: candidate co the request
--   OTP TRUOC KHI co row talent_profiles (chua tung apply job nao). Profile
--   duoc tao-neu-chua-co luc verify OTP thanh cong (xem TalentAuthServiceImpl).
--
-- WHY khong luu password/hash: dang nhap thuan OTP 6 so qua email, khong co
--   buoc dat password nao — mirror lua chon UX "khong can tai khoan" da ghi
--   trong TalentProfile.java.
-- ============================================================================

CREATE TABLE talent_otp_codes (
    id SERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    code VARCHAR(6) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    consumed_at TIMESTAMP,
    attempt_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP
);
CREATE INDEX IX_talent_otp_codes_email ON talent_otp_codes(email, created_at DESC);
