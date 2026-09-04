-- Exit-intent retention offer. Checkout still validates status, plan and dates server-side.
-- The code is intentionally upgrade-only so it cannot discount recurring top-ups.
INSERT INTO promo_codes (
    code, discount_type, percent_off, applicable_plans, applicable_periods,
    applies_to_topup, is_active, note, redeemed_count, valid_from, created_at
)
SELECT
    'STAY15', 'PERCENT', 15.00,
    '["PROFESSIONAL"]'::jsonb,
    '["MONTHLY", "YEARLY"]'::jsonb,
    FALSE, TRUE, 'Dashboard exit-intent retention offer', 0, now(), now()
WHERE NOT EXISTS (SELECT 1 FROM promo_codes WHERE UPPER(code) = 'STAY15');

-- Growth-market campaign shown only by the dashboard's South America/Africa targeting.
INSERT INTO promo_codes (
    code, discount_type, percent_off, applicable_plans, applicable_periods,
    applies_to_topup, is_active, note, redeemed_count, valid_from, created_at
)
SELECT
    'GROW40', 'PERCENT', 40.00,
    '["PROFESSIONAL"]'::jsonb,
    '["MONTHLY", "YEARLY"]'::jsonb,
    FALSE, TRUE, 'South America and Africa dashboard growth campaign', 0, now(), now()
WHERE NOT EXISTS (SELECT 1 FROM promo_codes WHERE UPPER(code) = 'GROW40');
