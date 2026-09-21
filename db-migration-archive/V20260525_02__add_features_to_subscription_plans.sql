-- ============================================================================
-- V20260525_02: Move plan features tu Java hardcode → DB (jsonb).
--
-- WHY jsonb thay vi text[] hoac bang rieng?
--   - text[]: PostgreSQL-specific, kho migrate sang DB khac, Hibernate map kho.
--   - bang rieng plan_features(plan_id, idx, text): JOIN moi lan render, over-engineered
--     cho list co thu tu it phan tu (5-15 items).
--   - jsonb: PostgreSQL native, Hibernate map qua @Column(columnDefinition = "jsonb")
--     hoac String JSON serialize. Don gian, query nhanh, indexable neu sau nay can.
--
-- WHY default '[]' bang empty array?
--   API tra plans → FE map features.length → array rong (chu khong null) tranh
--   crash o frontend. Default tai DB level = single source of truth.
-- ============================================================================

-- Add column. Cast '[]' to jsonb explicit vi PostgreSQL khong infer tu default.
ALTER TABLE subscription_plans
    ADD COLUMN IF NOT EXISTS features jsonb NOT NULL DEFAULT '[]'::jsonb;

-- ────────────────────────────────────────────────────────────────────────────
-- Seed features khop hardcode cu trong SubscriptionServiceImpl.
-- WHY seed o migration thay vi UI?
--   Sau khi deploy, app van phai chay duoc ngay − admin chua kip vao /admin/system/pricing
--   them features → page subscription empty features. Seed mac dinh giu UX nguyen ven.
-- ────────────────────────────────────────────────────────────────────────────
UPDATE subscription_plans
SET features = '[
    "1 unique operating center",
    "Manage up to 100 students",
    "Max 5 teachers & 4 staff",
    "App for Teachers & Students",
    "Basic curriculum management",
    "Smart Attendance & Scheduling",
    "Student progress tracking",
    "Basic reports",
    "Support via Email system"
]'::jsonb
WHERE code = 'TRIAL' AND (features IS NULL OR features = '[]'::jsonb);

UPDATE subscription_plans
SET features = '[
    "All features from Trial plan",
    "Scale up to 500 students",
    "Expand up to 35 teachers & staff",
    "Custom subdomain",
    "Website information management",
    "Unlimited MoovPass & Membership",
    "Unlimited job recruitment",
    "Automatic App notifications",
    "Connected bank accounts",
    "Student certificates",
    "In-depth reports",
    "24/7 Chat Support"
]'::jsonb
WHERE code = 'PROFESSIONAL' AND (features IS NULL OR features = '[]'::jsonb);

UPDATE subscription_plans
SET features = '[
    "All features from Professional plan",
    "Multi-branch centralized management",
    "Consolidated chain reports",
    "Remote training"
]'::jsonb
WHERE code = 'PROFESSIONAL_PLUS' AND (features IS NULL OR features = '[]'::jsonb);

UPDATE subscription_plans
SET features = '[
    "All Professional Plus features",
    "Dedicated success manager",
    "Custom SLA",
    "White-label option",
    "Enterprise SSO"
]'::jsonb
WHERE code = 'ENTERPRISE' AND (features IS NULL OR features = '[]'::jsonb);
