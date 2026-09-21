-- ============================================================================
-- V20260806_05: Them feature toggle `allow_tenant_academy` vao plan_limits.
--
-- BOI CANH: Academy Phase 7 — CENTER/COMPLEX (root tenant) tu tao khoa hoc
--   noi bo cho nhan su cua minh (KHAC voi khoa GLOBAL cua MoovPark, luon mien
--   phi cho moi tenant). Day la tinh nang tra phi (card Professional+).
--
-- WHY DEFAULT true + chi UPDATE TRIAL = false: giong het pattern
--   allow_certificates (V20260601_05) / allow_banners / allow_notifications —
--   chi Trial bi chan, default phu het goi tra phi + backfill khong can migrate
--   du lieu rieng cho tung goi.
-- ============================================================================

ALTER TABLE plan_limits
    ADD COLUMN IF NOT EXISTS allow_tenant_academy BOOLEAN NOT NULL DEFAULT true;

UPDATE plan_limits pl
SET allow_tenant_academy = false,
    updated_at           = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id
  AND sp.code = 'TRIAL'
  AND pl.allow_tenant_academy IS DISTINCT FROM false;
