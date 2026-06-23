-- ============================================================================
-- V20260623_02: Per-500-student block billing.
--
-- Model:
--   • Mỗi partner (branch) gồm sẵn 500 HS. Trần HS động =
--       partnerQuota × 500 + extraStudentBlocks × 500   (xem PlanQuotaValidator)
--   • Center muốn thêm HS mà KHÔNG thêm partner → mua block HS lẻ (top-up).
--   • Chỉ đếm HS status 'Currently studying' vào trần.
--   • Giá 1 block 500 HS: net 1,000,000₫ / S$50/tháng (list 2x + promo 50% như anchor).
--
-- max_students = -2 (METERED_BY_PARTNER) cho PROFESSIONAL → trần tính động.
-- Trial giữ 100 (static). Hyper/Plus giữ unlimited (-1).
-- ============================================================================

-- ────────────────────────────────────────────────────────────────────────────
-- 1. Partner: block HS mua thêm
-- ────────────────────────────────────────────────────────────────────────────
ALTER TABLE partners ADD COLUMN IF NOT EXISTS extra_student_blocks INTEGER;

-- ────────────────────────────────────────────────────────────────────────────
-- 2. plan_pricing: giá block HS (LIST, promo áp lên) + invoice snapshot
-- ────────────────────────────────────────────────────────────────────────────
ALTER TABLE plan_pricing ADD COLUMN IF NOT EXISTS student_block_price_vnd       BIGINT NOT NULL DEFAULT 0;
ALTER TABLE plan_pricing ADD COLUMN IF NOT EXISTS student_block_price_sgd_cents BIGINT NOT NULL DEFAULT 0;

ALTER TABLE invoice_subscriptions ADD COLUMN IF NOT EXISTS student_blocks INTEGER;

-- ────────────────────────────────────────────────────────────────────────────
-- 3. Set giá block HS cho pricing PROFESSIONAL đang active
--    list 2,000,000 / 10,000 cents (S$100) → promo 50% → net 1,000,000 / S$50
-- ────────────────────────────────────────────────────────────────────────────
UPDATE plan_pricing
SET student_block_price_vnd       = 2000000,
    student_block_price_sgd_cents = 10000
WHERE plan_id = (SELECT id FROM subscription_plans WHERE code = 'PROFESSIONAL')
  AND valid_to IS NULL;

-- ────────────────────────────────────────────────────────────────────────────
-- 4. PROFESSIONAL max_students → metered (-2). HS tính động theo partner + block.
-- ────────────────────────────────────────────────────────────────────────────
UPDATE plan_limits
SET max_students = -2,
    updated_at   = NOW()
WHERE plan_id = (SELECT id FROM subscription_plans WHERE code = 'PROFESSIONAL');
