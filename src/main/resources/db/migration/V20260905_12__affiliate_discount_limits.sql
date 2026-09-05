-- ============================================================================
-- Affiliate customer discount: them han dung + tran luot (A2).
--
-- VAN DE: customer_discount_percent (V20260728_06) khong co han su dung, khong
-- co tran luot, va AI GO CUNG DUOC GIAM — resolveCheckoutDiscount chi check
-- account.isActive(). Ma KOL lot len group san deal = giam gia vinh vien cho ca
-- thien ha. Bat doi xung ro rang voi promo_codes (von co ca valid_to lan
-- max_redemptions).
--
-- WHY dat tren affiliate_accounts thay vi bang rieng?
-- -> Day la DIEU KHOAN HOP DONG voi 1 nguoi (giong customer_discount_percent va
--    commission_percent_override da nam san o day), khong phai 1 chuong trinh
--    doc lap. Cung cho, cung vong doi, cung form admin.
--
-- WHY NULL = khong gioi han?
-- -> Giu nguyen hanh vi cua moi account dang chay. Admin siet lai tung account
--    theo hop dong that, khong bi he thong tu doi mo hinh sau lung.
--
-- LUU Y: het han/het luot KHONG lam ma ngung hoat dong — ma van gan referral
-- binh thuong (attribution la vinh vien, khong dinh toi giam gia), chi khong ra
-- so tien giam nua. Xem AffiliateServiceImpl.resolveCheckoutDiscount.
-- ============================================================================
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS discount_valid_to TIMESTAMP;

ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS discount_max_redemptions INT;

-- Dem luot da giam theo ma — chay o MOI lan validate checkout co ma affiliate,
-- va 1 lan nua khi admin mo tab Doi tac (batch group by).
CREATE INDEX IF NOT EXISTS IX_invoice_subscriptions_affiliate_code
    ON invoice_subscriptions(affiliate_discount_code)
    WHERE affiliate_discount_code IS NOT NULL;
