-- ============================================================================
-- V20260530_01: Bang plan_limits — capability quota theo tung goi.
--
-- WHY bang rieng, khong nhet vao subscription_plans.features (jsonb marketing)?
--   features = chuoi marketing hien thi tren pricing card, doi theo i18n/admin.
--   Neu enforce quota bang cach parse "100 students" -> vo ngay khi doi chu.
--   Limit PHAI la cot so rieng, type-safe, query nhanh. Tach giong cach
--   plan_pricing da tach gia ra khoi catalog.
--
-- WHY -1 = KHONG GIOI HAN (thay vi NULL)?
--   Giu cot NOT NULL (khong tri-state), validator chi can `if (limit < 0) return`.
--   Plus/Enterprise = full access -> tat ca -1.
--
-- WHY tu CREATE TABLE trong migration thay vi de Hibernate ddl-auto tao?
--   Spring Boot chay Flyway TRUOC Hibernate. Neu seed (INSERT) o migration nay
--   ma table chua ton tai (fresh DB) -> fail. CREATE TABLE IF NOT EXISTS ngay
--   tai day dam bao chay duoc ca fresh lan existing DB. Entity PlanLimit map
--   1:1, ddl-auto: update se no-op vi schema da khop.
--
-- WHY seed bang NOT EXISTS thay vi ON CONFLICT?
--   plan_id chua chac da co unique index luc Flyway chay tren DB cu (truoc khi
--   Hibernate validate) -> NOT EXISTS an toan + idempotent khi re-run.
-- ============================================================================

CREATE TABLE IF NOT EXISTS plan_limits (
    id                  SERIAL PRIMARY KEY,
    plan_id             INTEGER NOT NULL UNIQUE
                        REFERENCES subscription_plans (id) ON DELETE CASCADE,
    -- Numeric quota: -1 = unlimited, 0 = bi chan hoan toan, >0 = tran cu the.
    max_students        INTEGER NOT NULL DEFAULT -1,
    max_teachers        INTEGER NOT NULL DEFAULT -1,
    max_staff           INTEGER NOT NULL DEFAULT -1,
    max_classes         INTEGER NOT NULL DEFAULT -1,
    max_courses         INTEGER NOT NULL DEFAULT -1,
    max_bank_accounts   INTEGER NOT NULL DEFAULT -1,
    -- Feature toggle (boolean): false = goi khong duoc dung tinh nang.
    allow_moovpass      BOOLEAN NOT NULL DEFAULT true,
    allow_events        BOOLEAN NOT NULL DEFAULT true,
    allow_recruitment   BOOLEAN NOT NULL DEFAULT true,
    note                VARCHAR(255),
    created_at          TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP
);

-- ────────────────────────────────────────────────────────────────────────────
-- Seed limit cho 4 goi (join theo subscription_plans.code).
--
--   Goi              | HS  | GV | NV | Lop | Khoa | Bank | MoovPass/Event/Recruit
--   TRIAL            | 100 |  5 |  4 |   5 |    3 |    0 |  off / off / off
--   PROFESSIONAL     | 500 | 20 | 15 |  -1 |   -1 |    1 |  on  / on  / on
--   PROFESSIONAL_PLUS|  -1 | -1 | -1 |  -1 |   -1 |   -1 |  on  / on  / on
--   ENTERPRISE       |  -1 | -1 | -1 |  -1 |   -1 |   -1 |  on  / on  / on
-- ────────────────────────────────────────────────────────────────────────────
INSERT INTO plan_limits (
    plan_id, max_students, max_teachers, max_staff, max_classes, max_courses,
    max_bank_accounts, allow_moovpass, allow_events, allow_recruitment, note, created_at
)
SELECT id, 100, 5, 4, 5, 3, 0, false, false, false, 'Trial limits seed', NOW()
FROM subscription_plans WHERE code = 'TRIAL'
  AND NOT EXISTS (SELECT 1 FROM plan_limits WHERE plan_id = subscription_plans.id)
UNION ALL
SELECT id, 500, 20, 15, -1, -1, 1, true, true, true, 'Professional limits seed', NOW()
FROM subscription_plans WHERE code = 'PROFESSIONAL'
  AND NOT EXISTS (SELECT 1 FROM plan_limits WHERE plan_id = subscription_plans.id)
UNION ALL
SELECT id, -1, -1, -1, -1, -1, -1, true, true, true, 'Professional Plus limits seed', NOW()
FROM subscription_plans WHERE code = 'PROFESSIONAL_PLUS'
  AND NOT EXISTS (SELECT 1 FROM plan_limits WHERE plan_id = subscription_plans.id)
UNION ALL
SELECT id, -1, -1, -1, -1, -1, -1, true, true, true, 'Enterprise unlimited seed', NOW()
FROM subscription_plans WHERE code = 'ENTERPRISE'
  AND NOT EXISTS (SELECT 1 FROM plan_limits WHERE plan_id = subscription_plans.id);
