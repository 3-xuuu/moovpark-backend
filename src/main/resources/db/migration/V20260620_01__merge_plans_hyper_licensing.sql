-- ============================================================================
-- V20260620_01: Gộp Professional + Professional Plus → 1 gói; Enterprise → Hyper Licensing.
--
-- Thay đổi:
--   1. ENTERPRISE  → HYPER_LICENSING (đổi code + display_name, giữ is_purchasable=false)
--   2. PROFESSIONAL_PLUS → deactivate (is_active=false, is_purchasable=false)
--      Giữ row trong DB để invoice lịch sử không mất foreign key.
--   3. PROFESSIONAL → enable extra-partner pricing theo bảng giá 2026:
--        base: 2,400,000 VNĐ/tháng | SGD $120/tháng (= 12,000 cents)
--        extra/center: 1,000,000 VNĐ/tháng | $50/tháng (= 5,000 cents)
--        yearly_discount_percent: 17% (→ ~$100/tháng khi trả năm)
--      Kết thúc pricing cũ (set valid_to=NOW()), tạo pricing row mới.
--   4. plan_limits: PROFESSIONAL nâng lên unlimited (khớp với Plus cũ).
--   5. Partners có planName='Professional Plus' → migrate sang 'Professional'.
-- ============================================================================

-- ────────────────────────────────────────────────────────────────────────────
-- 1. Rename ENTERPRISE → HYPER_LICENSING
-- ────────────────────────────────────────────────────────────────────────────
UPDATE subscription_plans
SET code          = 'HYPER_LICENSING',
    display_name  = 'Hyper Licensing',
    is_purchasable = false,
    sort_order     = 99,
    updated_at     = NOW()
WHERE code = 'ENTERPRISE';

-- ────────────────────────────────────────────────────────────────────────────
-- 2. Deactivate PROFESSIONAL_PLUS (giữ row cho FK invoice)
-- ────────────────────────────────────────────────────────────────────────────
UPDATE subscription_plans
SET is_active      = false,
    is_purchasable = false,
    updated_at     = NOW()
WHERE code = 'PROFESSIONAL_PLUS';

-- ────────────────────────────────────────────────────────────────────────────
-- 3a. Kết thúc pricing hiện tại của PROFESSIONAL
-- ────────────────────────────────────────────────────────────────────────────
UPDATE plan_pricing
SET valid_to = NOW()
WHERE plan_id = (SELECT id FROM subscription_plans WHERE code = 'PROFESSIONAL')
  AND valid_to IS NULL;

-- ────────────────────────────────────────────────────────────────────────────
-- 3b. Tạo pricing mới cho PROFESSIONAL (merged plan — 2026 pricing)
--     base:  2,400,000 VNĐ/tháng | S$120/tháng (12,000 SGD cents)
--     extra: 1,000,000 VNĐ/center | S$50/center (5,000 SGD cents)
--     yearly_discount: 17% → ~S$100/tháng khi trả năm
-- ────────────────────────────────────────────────────────────────────────────
INSERT INTO plan_pricing (
    plan_id,
    base_price_vnd, base_price_sgd_cents,
    extra_partner_price_vnd, extra_partner_price_sgd_cents,
    discount_percent, yearly_discount_percent,
    valid_from, valid_to,
    note, created_at
)
SELECT
    id,
    2400000, 12000,
    1000000, 5000,
    0, 17,
    NOW(), NULL,
    'Merged Pro+Plus 2026 — base S$120/mo, extra +S$50/center', NOW()
FROM subscription_plans
WHERE code = 'PROFESSIONAL';

-- ────────────────────────────────────────────────────────────────────────────
-- 4. plan_limits: nâng PROFESSIONAL lên unlimited (khớp Plus cũ)
--    PROFESSIONAL hiện: 500 HS / 20 GV / 15 NV / 1 bank — nâng lên -1
-- ────────────────────────────────────────────────────────────────────────────
UPDATE plan_limits
SET max_students      = -1,
    max_teachers      = -1,
    max_staff         = -1,
    max_bank_accounts = -1,
    updated_at        = NOW()
WHERE plan_id = (SELECT id FROM subscription_plans WHERE code = 'PROFESSIONAL');

-- ────────────────────────────────────────────────────────────────────────────
-- 5. Migrate Partner.plan_name: Professional Plus → Professional
--    Sub-partners (cascade) cũng cần migrate vì planName lưu displayName.
-- ────────────────────────────────────────────────────────────────────────────
UPDATE partners
SET plan_name = 'Professional'
WHERE plan_name = 'Professional Plus';

-- ────────────────────────────────────────────────────────────────────────────
-- 6. Migrate Partner.plan_name: Enterprise → Hyper Licensing
-- ────────────────────────────────────────────────────────────────────────────
UPDATE partners
SET plan_name = 'Hyper Licensing'
WHERE plan_name = 'Enterprise';
