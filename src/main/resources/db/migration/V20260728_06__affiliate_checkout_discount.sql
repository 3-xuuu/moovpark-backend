-- ============================================================================
-- Affiliate checkout discount (A1 + B1) — ma KOL vua giam gia cho khach vua
-- gan referral NGAY LUC MUA GOI, khong chi luc dang ky.
--
-- WHY customer_discount_percent RIENG cho tung account (khong dung chung 1
-- muc cho moi KOL)?
-- -> Business: "tuy theo dam phan" — moi KOL 1 muc khac nhau (10%/5%/3%...).
--    NULL/0 = KHONG the giam gia (hanh vi cu, moi affiliate hien tai deu
--    NULL) — ma van dung duoc de GAN referral (attribution thuan tuy),
--    chi khong dua ra discount o checkout.
-- ============================================================================
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS customer_discount_percent NUMERIC(5,2);

-- Snapshot ma + so tien giam vao invoice — audit "khach nay duoc giam bao
-- nhieu qua ma cua ai". TACH KHOI promo_code_id/promo_code (2 he thong doc
-- lap, 1 invoice CHI dung 1 trong 2 — xem SubscriptionServiceImpl.applyPromoIfPresent).
ALTER TABLE invoice_subscriptions
    ADD COLUMN IF NOT EXISTS affiliate_discount_code VARCHAR(12);

ALTER TABLE invoice_subscriptions
    ADD COLUMN IF NOT EXISTS affiliate_discount_amount BIGINT;
