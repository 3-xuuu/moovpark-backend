-- ============================================================================
-- Promo code: gioi han so luot 1 KHACH duoc dung 1 ma (A1).
--
-- VAN DE: truoc day chi co max_redemptions TOAN HE THONG. 1 partner co the
-- dung di dung lai cung 1 ma khong gioi han — dac biet nguy hiem voi
-- applies_to_topup=true (mac dinh): mua top-up slot 10 lan, giam 50% ca 10 lan,
-- hoan toan hop le theo logic cu.
--
-- WHY khong tao bang promo_redemptions?
-- -> invoice_subscriptions DA snapshot promo_code_id + partner_id + payment_status.
--    Dem tu do la nguon chan ly that su (chi don DA TRA tien moi tinh la 1 luot),
--    khong the lech voi bang phu. Them bang moi = them 1 cho de lech.
--
-- WHY NULL = khong gioi han (khong phai 1)?
-- -> Nhat quan voi max_redemptions (NULL = vo han) va KHONG doi hanh vi cua cac
--    ma DANG CHAY tren prod. Ma moi duoc bao ve boi FE prefill san "1" o form
--    tao ma — xem promo-client.tsx.
-- ============================================================================
ALTER TABLE promo_codes
    ADD COLUMN IF NOT EXISTS max_redemptions_per_partner INT;

-- Dem luot dung theo (ma, khach) chay o MOI lan validate checkout — khong co
-- index nay se seq scan invoice_subscriptions moi lan khach go ma.
CREATE INDEX IF NOT EXISTS IX_invoice_subscriptions_promo_partner
    ON invoice_subscriptions(promo_code_id, partner_id)
    WHERE promo_code_id IS NOT NULL;
