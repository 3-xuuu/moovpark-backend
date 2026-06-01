-- ============================================================================
-- V20260601_03: Reword feature "Custom subdomain" tren pricing card PROFESSIONAL.
--
-- BOI CANH: Trang public/subdomain rieng la dac quyen COMPLEX (tu cau hinh). CENTER
--   (Pro/Plus) VAN co subdomain nhung phai LIEN HE ADMIN de cau hinh (admin provision
--   thu cong) — khong self-service. Card cu ghi "Custom subdomain" → hieu nham la
--   self-service. Doi thanh nhan ro "admin-assisted".
--
-- WHY UPDATE `features` (source EN) + RESET `features_i18n` cua Pro?
--   features_i18n duoc TranslationListener tu sinh tu source EN (async) khi admin
--   save plan. SQL khong trigger duoc dich → de mang dich cu se con chuoi
--   "Custom subdomain" (vd vi: "Ten mien tuy chinh") → van sai o ngon ngu khac.
--   Reset '{}' → FE fallback ve source EN (da dung) cho moi ngon ngu cho den khi
--   admin mo /admin/system/pricing bam Save → dich lai toan bo (dung wording moi).
--   Chap nhan tam thoi Pro card hien EN o vi/zh/... — dung con hon hua sai.
--
-- WHY chi Pro (khong Plus/Enterprise)?
--   Chuoi literal "Custom subdomain" chi nam trong mang features cua PROFESSIONAL.
--   Plus card ghi "All features from Professional plan" (ke thua) → khong can sua.
-- ============================================================================

-- 1) Doi chuoi trong source EN (giu nguyen cac dong khac qua jsonb cast text + replace).
UPDATE subscription_plans
SET features = REPLACE(
        features::text,
        '"Custom subdomain"',
        '"Custom subdomain (admin-assisted setup)"'
    )::jsonb
WHERE code = 'PROFESSIONAL'
  AND features::text LIKE '%"Custom subdomain"%';

-- 2) Reset i18n cua Pro → FE fallback ve source EN dung den khi admin re-save de dich lai.
UPDATE subscription_plans
SET features_i18n = '{}'::jsonb
WHERE code = 'PROFESSIONAL';
