-- ============================================================================
-- V20260525_01: Seed subscription_plans + plan_pricing cho PostgreSQL.
--
-- WHY can migration nay?
--   Migration cu V20260519_01 viet bang MSSQL syntax (IF OBJECT_ID, IDENTITY,
--   BIT, GO...) — KHONG chay duoc tren PostgreSQL. Cong them baseline-version
--   = 20260519.03 trong application.yml → Flyway skip toan bo migration <=
--   baseline. Ket qua: 2 bang duoc Hibernate ddl-auto tu tao nhung TRONG data
--   → API /subscription/plans tra plans=[] → UI khong render plan cards.
--
-- WHY seed bang ON CONFLICT thay vi IF NOT EXISTS?
--   PostgreSQL idiomatic. Re-run migration neu can (vd dev reset DB) khong fail.
-- ============================================================================

-- ────────────────────────────────────────────────────────────────────────────
-- Seed subscription_plans (4 rows — khop voi PlanType enum)
-- ────────────────────────────────────────────────────────────────────────────
INSERT INTO subscription_plans (code, display_name, min_partners, is_purchasable, is_active, sort_order, created_at)
VALUES
    ('TRIAL',              'Trial',              1, false, true,  0, NOW()),
    ('PROFESSIONAL',       'Professional',       1, true,  true,  1, NOW()),
    ('PROFESSIONAL_PLUS',  'Professional Plus',  2, true,  true,  2, NOW()),
    ('ENTERPRISE',         'Enterprise',         1, false, true, 99, NOW())
ON CONFLICT (code) DO NOTHING;

-- ────────────────────────────────────────────────────────────────────────────
-- Seed plan_pricing (gia khop hardcode cu trong PlanType enum)
--   PROFESSIONAL:       3,000,000 VND / 11,900 SGD cents ($119)
--   PROFESSIONAL_PLUS:  4,250,000 VND / 16,900 SGD cents, extra 1,250,000/5000
--   Yearly discount 17% cho Pro/Plus, 0% cho Trial/Enterprise
--
-- WHY NOT EXISTS check?
--   Avoid duplicate seed neu migration re-run (idempotent).
-- ────────────────────────────────────────────────────────────────────────────
INSERT INTO plan_pricing (
    plan_id, base_price_vnd, base_price_sgd_cents,
    extra_partner_price_vnd, extra_partner_price_sgd_cents,
    discount_percent, yearly_discount_percent, valid_from, valid_to, note, created_at
)

SELECT id, 0, 0, 0, 0, 0, 0, TIMESTAMP '2020-01-01', NULL::timestamp, 'Initial seed', NOW()
FROM subscription_plans WHERE code = 'TRIAL'
  AND NOT EXISTS (SELECT 1 FROM plan_pricing WHERE plan_id = subscription_plans.id)
UNION ALL
SELECT id, 3000000, 11900, 0, 0, 0, 17, TIMESTAMP '2020-01-01', NULL::timestamp, 'Initial seed', NOW()
FROM subscription_plans WHERE code = 'PROFESSIONAL'
  AND NOT EXISTS (SELECT 1 FROM plan_pricing WHERE plan_id = subscription_plans.id)
UNION ALL
SELECT id, 4250000, 16900, 1250000, 5000, 0, 17, TIMESTAMP '2020-01-01', NULL::timestamp, 'Initial seed', NOW()
FROM subscription_plans WHERE code = 'PROFESSIONAL_PLUS'
  AND NOT EXISTS (SELECT 1 FROM plan_pricing WHERE plan_id = subscription_plans.id)
UNION ALL
SELECT id, 0, 0, 0, 0, 0, 0, TIMESTAMP '2020-01-01', NULL::timestamp, 'Initial seed', NOW()
FROM subscription_plans WHERE code = 'ENTERPRISE'
  AND NOT EXISTS (SELECT 1 FROM plan_pricing WHERE plan_id = subscription_plans.id);
