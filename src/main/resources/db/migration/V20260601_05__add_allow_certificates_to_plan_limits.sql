-- ============================================================================
-- V20260601_05: Them feature toggle `allow_certificates` vao plan_limits.
--
-- BOI CANH: "Chung chi hoc vien" la tinh nang tra phi (card Professional).
--   Trial KHONG duoc cap chung chi. Pro/Plus/Enterprise deu duoc.
--
-- WHY DEFAULT true + chi UPDATE TRIAL = false: giong pattern allow_banners /
--   allow_notifications — chi Trial bi chan, default phu het goi tra phi + backfill.
-- ============================================================================

ALTER TABLE plan_limits
    ADD COLUMN IF NOT EXISTS allow_certificates BOOLEAN NOT NULL DEFAULT true;

UPDATE plan_limits pl
SET allow_certificates = false,
    updated_at         = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id
  AND sp.code = 'TRIAL'
  AND pl.allow_certificates IS DISTINCT FROM false;
