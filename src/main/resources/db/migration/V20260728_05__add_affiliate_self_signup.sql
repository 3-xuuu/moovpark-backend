-- ============================================================================
-- Affiliate self-signup (KOL/cong tac vien STANDALONE) — them dang nhap rieng.
--
-- WHY affiliate_accounts co password RIENG thay vi tao row trong `users`?
-- -> Mirror y het Investment (portal.moovpark.com): KOL KHONG co tenant, khong
--    thuoc cay Partner, khong dung bat ky quyen van hanh nao cua app chinh.
--    Nhet vao `users` se keo theo ca bo role/permission + nguy co username
--    trung voi User that (chinh loi da gap o portal investor, xem AppConfig
--    #investorUserDetailsService). Tach namespace auth han cho sach.
--
-- WHY khong them cot `code` nullable cho PENDING?
-- -> Van sinh code ngay luc dang ky. Code cua account PENDING la VO HAI:
--    AffiliateServiceImpl.attribute() check isActive() (chi 'ACTIVE') nen
--    PENDING khong gan duoc khach, khong an duoc hoa hong. Giu code NOT NULL
--    tranh phai sua unique index + moi nhanh doc code phai check null.
-- ============================================================================

ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS password VARCHAR(255);

-- Ho so tu dang ky cho duyet. Status hop le sau migration nay:
--   PENDING (moi dang ky, chua duyet) | ACTIVE | SUSPENDED | REJECTED
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP;

ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS approved_by_user_id INT;

-- Ly do tu choi — hien cho KOL biet khi ho dang nhap/hoi lai.
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS reject_reason VARCHAR(255);

-- Kenh/mang xa hoi cua KOL — admin can de tham dinh truoc khi duyet.
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS channel_url VARCHAR(500);

ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS audience_note VARCHAR(500);

-- WHY UNIQUE tren email (partial, chi row co email)?
-- -> Email la USERNAME dang nhap cua KOL. Trung email = 2 account cung dang
--    nhap duoc bang 1 email → affiliateUserDetailsService khong biet chon row
--    nao. Partial vi affiliate loai PARTNER/INVESTMENT cu co the khong co email.
CREATE UNIQUE INDEX IF NOT EXISTS UX_affiliate_accounts_email
    ON affiliate_accounts(LOWER(email))
    WHERE email IS NOT NULL;
