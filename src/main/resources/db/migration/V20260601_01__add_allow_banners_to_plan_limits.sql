-- ============================================================================
-- V20260601_01: Them feature toggle `allow_banners` vao plan_limits.
--
-- WHY migration moi thay vi sua V20260530_01?
--   Flyway dung checksum tren migration da apply — sua file cu se lam fail
--   validate tren moi DB da chay. Them feature = them migration moi, idempotent.
--
-- WHY DEFAULT true + chi UPDATE TRIAL = false?
--   Banner hien thi o app marketing. Rule: chi Trial bi chan, moi goi tra phi
--   (Professional / Plus / Enterprise) deu duoc. DEFAULT true phu het 3 goi tra
--   phi (va backfill row cu); chi can ha co TRIAL xuong false.
--
-- WHY ADD COLUMN IF NOT EXISTS?
--   Idempotent khi re-run; an toan ca khi Hibernate ddl-auto da kip tao cot
--   (entity PlanLimit map 1:1) — tranh "column already exists".
-- ============================================================================

ALTER TABLE plan_limits
    ADD COLUMN IF NOT EXISTS allow_banners BOOLEAN NOT NULL DEFAULT true;

-- Chi Trial bi chan tao banner; cac goi tra phi giu DEFAULT true.
UPDATE plan_limits pl
SET allow_banners = false,
    updated_at    = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id
  AND sp.code = 'TRIAL'
  AND pl.allow_banners IS DISTINCT FROM false;
