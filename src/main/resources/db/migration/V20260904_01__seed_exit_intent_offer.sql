-- Exit-intent retention offer. Checkout still validates status, plan and dates server-side.
-- The code is intentionally upgrade-only so it cannot discount recurring top-ups.
INSERT INTO promo_codes (
    code, discount_type, percent_off, applicable_plans, applicable_periods,
    applies_to_topup, is_active, note
)
VALUES (
    'STAY15', 'PERCENT', 15.00,
    '["PROFESSIONAL", "PROFESSIONAL_PLUS"]'::jsonb,
    '["MONTHLY", "YEARLY"]'::jsonb,
    FALSE, TRUE, 'Dashboard exit-intent retention offer'
)
ON CONFLICT (code) DO NOTHING;

-- Growth-market campaign shown only by the dashboard's South America/Africa targeting.
INSERT INTO promo_codes (
    code, discount_type, percent_off, applicable_plans, applicable_periods,
    applies_to_topup, is_active, note
)
VALUES (
    'GROW40', 'PERCENT', 40.00,
    '["PROFESSIONAL", "PROFESSIONAL_PLUS"]'::jsonb,
    '["MONTHLY", "YEARLY"]'::jsonb,
    FALSE, TRUE, 'South America and Africa dashboard growth campaign'
)
ON CONFLICT (code) DO NOTHING;
