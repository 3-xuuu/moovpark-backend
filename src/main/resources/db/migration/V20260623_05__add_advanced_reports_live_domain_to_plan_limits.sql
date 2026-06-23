-- ============================================================================
-- V20260623_03: 3 feature toggle moi vao plan_limits.
--   - allow_advanced_reports : Bao cao nang cao (report template builder)
--   - allow_live_sessions    : Goi video & phong hoc truc tuyen (HybeLive)
--   - allow_custom_domain    : Website + ten mien rieng
--
-- BOI CANH (khop marketing pricing card):
--   * Bao cao nang cao + Live: tinh nang Pro tro len. Trial = off; Professional +
--     Hyper License = on.
--   * Custom domain: CHI Hyper License (giong Complex). Trial + Professional = off.
--
-- NOTE: PROFESSIONAL_PLUS da bo (merge vao PROFESSIONAL, V20260620_01) → khong dong toi.
--
-- WHY DEFAULT true + chi UPDATE xuong false cho goi bi chan?
--   -> Giong pattern allow_banners/allow_certificates. Hyper License KHONG co row
--      plan_limits (chi seed TRIAL/PROFESSIONAL) → validator fail-open coi nhu cho
--      phep = full access. Nen chi can ha co cac goi bi gioi han.
-- ============================================================================

ALTER TABLE plan_limits
    ADD COLUMN IF NOT EXISTS allow_advanced_reports BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE plan_limits
    ADD COLUMN IF NOT EXISTS allow_live_sessions    BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE plan_limits
    ADD COLUMN IF NOT EXISTS allow_custom_domain    BOOLEAN NOT NULL DEFAULT true;

-- Bao cao nang cao + Live: chi Trial bi chan.
UPDATE plan_limits pl
SET allow_advanced_reports = false,
    allow_live_sessions     = false,
    updated_at              = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id
  AND sp.code = 'TRIAL';

-- Custom domain: Trial + Professional deu off (chi Hyper License on qua fail-open
-- vi khong co row plan_limits).
UPDATE plan_limits pl
SET allow_custom_domain = false,
    updated_at          = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id
  AND sp.code IN ('TRIAL', 'PROFESSIONAL');
