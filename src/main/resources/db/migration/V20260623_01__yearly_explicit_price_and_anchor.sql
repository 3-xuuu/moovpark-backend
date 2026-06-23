-- ============================================================================
-- V20260623_01: Giá năm explicit (số tròn) + anchor pricing cho PROFESSIONAL.
--
-- WHY?
--   1. Model yearly cũ suy từ yearly_discount_percent → KHÔNG cho số tròn:
--      2,400,000 × 12 × (1-16.67%) = 23,999,... (lẻ). Business muốn niêm yết
--      giá năm CHỐT 24,000,000₫ (= 2,000,000/tháng) / S$1200 (= S$100/tháng).
--      Thêm 2 cột yearly_price_vnd / yearly_price_sgd_cents (= LIST, trước promo).
--      NULL = fallback computeYearly (% cũ). Set > 0 = dùng thẳng.
--
--   2. Anchor pricing: niêm yết giá LIST cao + promo 50% → khách thấy gạch ngang,
--      net = giá thật. Mốt tăng giá = hạ discount, không phải đổi base.
--      Vì promo áp lên CẢ base + extra + yearly nên list phải ×2 để net đúng:
--        base   list 4,800,000₫ / S$240  → net 2,400,000₫ / S$120
--        extra  list 2,000,000₫ / S$100  → net 1,000,000₫ / S$50
--        yearly list 48,000,000₫ / S$2400 → net 24,000,000₫ / S$1200 (=2M/S$100/mo)
-- ============================================================================

-- ────────────────────────────────────────────────────────────────────────────
-- 1. Thêm cột giá năm explicit (nullable — NULL = suy theo %)
-- ────────────────────────────────────────────────────────────────────────────
ALTER TABLE plan_pricing ADD COLUMN IF NOT EXISTS yearly_price_vnd       BIGINT;
ALTER TABLE plan_pricing ADD COLUMN IF NOT EXISTS yearly_price_sgd_cents BIGINT;

-- ────────────────────────────────────────────────────────────────────────────
-- 2. Đóng pricing PROFESSIONAL hiện tại
-- ────────────────────────────────────────────────────────────────────────────
UPDATE plan_pricing
SET valid_to = NOW()
WHERE plan_id = (SELECT id FROM subscription_plans WHERE code = 'PROFESSIONAL')
  AND valid_to IS NULL;

-- ────────────────────────────────────────────────────────────────────────────
-- 3. Tạo pricing mới PROFESSIONAL — anchor 50% + giá năm explicit
--    base   list 4,800,000 / 24,000 cents (S$240), promo 50% → 2,400,000 / S$120
--    extra  list 2,000,000 / 10,000 cents (S$100), promo 50% → 1,000,000 / S$50
--    yearly list 48,000,000 / 240,000 cents (S$2400), promo 50% → 24M / S$1200
-- ────────────────────────────────────────────────────────────────────────────
INSERT INTO plan_pricing (
    plan_id,
    base_price_vnd, base_price_sgd_cents,
    extra_partner_price_vnd, extra_partner_price_sgd_cents,
    discount_percent, yearly_discount_percent,
    yearly_price_vnd, yearly_price_sgd_cents,
    valid_from, valid_to,
    note, created_at
)
SELECT
    id,
    4800000, 24000,
    2000000, 10000,
    50, 16.67,
    48000000, 240000,
    NOW(), NULL,
    'Anchor 2026 — list 2x, promo 50%. Net 2.4M/S$120/mo, yearly 24M/S$1200 (2M/S$100/mo)', NOW()
FROM subscription_plans
WHERE code = 'PROFESSIONAL';
