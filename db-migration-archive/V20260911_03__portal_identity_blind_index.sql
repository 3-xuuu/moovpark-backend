-- Ma hoa email/phone/address cua tai khoan portal + doi tac (investments,
-- affiliate_accounts, talent_profiles, talent_otp_codes, meeting_bookings,
-- partners, success_managers, staffs fallback). Cung pattern V20260911_02:
--   email_hash = HMAC-SHA256(trim + lowercase) -> findByEmail/existsByEmail.
-- Backfill boi PiiIndexBackfill luc boot. Khong dat UNIQUE tren hash (xem _02).
-- UNIQUE cu tren email plaintext (ux_investments_email, UX_affiliate_accounts_email,
-- talent_profiles.email) tro nen vo hieu tren ciphertext — dedupe qua existsBy*.

ALTER TABLE investments        ADD COLUMN IF NOT EXISTS email_hash VARCHAR(64);
ALTER TABLE affiliate_accounts ADD COLUMN IF NOT EXISTS email_hash VARCHAR(64);
ALTER TABLE talent_profiles    ADD COLUMN IF NOT EXISTS email_hash VARCHAR(64);
ALTER TABLE talent_otp_codes   ADD COLUMN IF NOT EXISTS email_hash VARCHAR(64);
ALTER TABLE meeting_bookings   ADD COLUMN IF NOT EXISTS email_hash VARCHAR(64);
ALTER TABLE partners           ADD COLUMN IF NOT EXISTS email_hash VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_investments_email_hash        ON investments (email_hash);
CREATE INDEX IF NOT EXISTS idx_affiliate_accounts_email_hash ON affiliate_accounts (email_hash);
CREATE INDEX IF NOT EXISTS idx_talent_profiles_email_hash    ON talent_profiles (email_hash);
CREATE INDEX IF NOT EXISTS idx_talent_otp_codes_email_hash   ON talent_otp_codes (email_hash);
CREATE INDEX IF NOT EXISTS idx_meeting_bookings_email_hash   ON meeting_bookings (email_hash);
CREATE INDEX IF NOT EXISTS idx_partners_email_hash           ON partners (email_hash);

-- Ciphertext AES-GCM + Base64 dai ~1.4x plaintext + 40 ky tu -> cot VARCHAR(15/50/100)
-- se tran. Noi ve TEXT (PG: doi kieu varchar->text khong rewrite bang). Noi luon
-- cac cot da ma hoa o dot truoc (address 255, phone 30/50...) cho an toan.
-- GOTCHA: ddl-auto=update (Hibernate 6) EP kieu cot theo entity sau khi Flyway
-- chay -> ALTER o day bi doi nguoc ve varchar neu entity con khai length. Vi vay
-- moi cot ma hoa PHAI khai @Column(columnDefinition = "TEXT") tren entity; ALTER
-- duoi day giu de schema dung ca khi tat ddl-auto (Phase 2: validate).
ALTER TABLE investments        ALTER COLUMN email TYPE TEXT, ALTER COLUMN phone TYPE TEXT, ALTER COLUMN address TYPE TEXT;
ALTER TABLE affiliate_accounts ALTER COLUMN email TYPE TEXT, ALTER COLUMN phone TYPE TEXT, ALTER COLUMN address_line TYPE TEXT;
ALTER TABLE talent_profiles    ALTER COLUMN email TYPE TEXT, ALTER COLUMN phone TYPE TEXT;
ALTER TABLE talent_otp_codes   ALTER COLUMN email TYPE TEXT;
ALTER TABLE meeting_bookings   ALTER COLUMN email TYPE TEXT, ALTER COLUMN phone TYPE TEXT;
ALTER TABLE success_managers   ALTER COLUMN email TYPE TEXT, ALTER COLUMN phone TYPE TEXT;
ALTER TABLE partners           ALTER COLUMN email TYPE TEXT, ALTER COLUMN phone TYPE TEXT, ALTER COLUMN address TYPE TEXT;
ALTER TABLE staffs             ALTER COLUMN email TYPE TEXT, ALTER COLUMN phone TYPE TEXT;
ALTER TABLE users              ALTER COLUMN username TYPE TEXT, ALTER COLUMN email TYPE TEXT, ALTER COLUMN phone_number TYPE TEXT;
ALTER TABLE parents            ALTER COLUMN phone TYPE TEXT, ALTER COLUMN email TYPE TEXT, ALTER COLUMN address TYPE TEXT;
ALTER TABLE teachers           ALTER COLUMN email TYPE TEXT, ALTER COLUMN phone_number TYPE TEXT, ALTER COLUMN address TYPE TEXT;
ALTER TABLE students           ALTER COLUMN cccd TYPE TEXT;
