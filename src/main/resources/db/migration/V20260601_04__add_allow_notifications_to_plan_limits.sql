-- ============================================================================
-- V20260601_04: Them feature toggle `allow_notifications` vao plan_limits.
--
-- BOI CANH: "Thong bao tu dong ve App" la tinh nang tra phi (card Professional).
--   Trial KHONG duoc gui push notification. Cac goi tra phi (Pro/Plus/Enterprise)
--   deu duoc.
--
-- WHY DEFAULT true + chi UPDATE TRIAL = false?
--   Giong pattern allow_banners: chi Trial bi chan; default true phu het goi tra
--   phi + backfill row cu. Idempotent (IS DISTINCT FROM).
-- ============================================================================

ALTER TABLE plan_limits
    ADD COLUMN IF NOT EXISTS allow_notifications BOOLEAN NOT NULL DEFAULT true;

UPDATE plan_limits pl
SET allow_notifications = false,
    updated_at          = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id
  AND sp.code = 'TRIAL'
  AND pl.allow_notifications IS DISTINCT FROM false;
