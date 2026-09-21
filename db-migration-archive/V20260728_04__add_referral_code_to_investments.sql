-- Affiliate Luong 2 (MoovOS Franchise/Scale-up) — snapshot ma gioi thieu tai
-- luc dang ky portal (/moovos-franchise, /moovpark-licensing). Attribution
-- THAT SU (AffiliateReferral) xay ra 2 lan:
--   1. Luc tao Investment: referredType=INVESTMENT (hien thi som len dashboard
--      doi tac giong 1 "lead", dung yeu cau real-time analytics).
--   2. Luc AdminInvestmentController#initializeCenter tao Partner that:
--      referredType=PARTNER tren partnerId moi — vi royalty_periods/accrueRoyalty
--      key theo partnerId, khong phai investmentId.
-- Cot nay chi la snapshot RAW CODE de buoc 2 tu resolve lai (khong doc lai tu
-- affiliate_referrals cua buoc 1).
ALTER TABLE investments
    ADD COLUMN IF NOT EXISTS referral_code VARCHAR(12);
