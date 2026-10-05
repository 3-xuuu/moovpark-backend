-- V30 — Ví điểm W6: thưởng học tập (docs/WALLET_POINTS_PLAN.md §7.13). Trung tâm / tổ hợp tự đặt luật; job cộng điểm
-- THƯỞNG vào ví của phụ huynh khi bé đạt (đi học đủ tháng, nộp bài đúng hạn).
--
-- Không dùng khối DO $$ ... $$ (xem V8): ScriptUtils của Spring cắt câu lệnh theo dấu chấm phẩy.

-- Ngân sách thưởng mỗi tháng của cả cây và trần mỗi bé mỗi tháng. NULL = không giới hạn.
ALTER TABLE point_programs ADD COLUMN IF NOT EXISTS reward_monthly_budget_points integer;
ALTER TABLE point_programs ADD COLUMN IF NOT EXISTS reward_student_monthly_cap integer;
ALTER TABLE point_programs ADD CONSTRAINT ck_point_programs_reward_budget
    CHECK (reward_monthly_budget_points IS NULL OR reward_monthly_budget_points > 0);
ALTER TABLE point_programs ADD CONSTRAINT ck_point_programs_reward_cap
    CHECK (reward_student_monthly_cap IS NULL OR reward_student_monthly_cap > 0);

CREATE TABLE IF NOT EXISTS point_reward_rules (
    id                  serial PRIMARY KEY,
    root_partner_id     integer      NOT NULL,
    rule_type           varchar(40)  NOT NULL,
    enabled             boolean      DEFAULT true NOT NULL,
    points              integer      NOT NULL,
    -- NULL = cả cây; khác NULL = chỉ học sinh học ở chi nhánh / khu này.
    scope_partner_id    integer,
    -- Đi học đủ tháng: số buổi tối thiểu trong tháng mới xét (tránh thưởng bé chỉ học 1 buổi).
    min_sessions        integer,
    updated_by_user_id  integer,
    created_at          timestamp,
    updated_at          timestamp,
    CONSTRAINT fk_point_reward_rules_root FOREIGN KEY (root_partner_id) REFERENCES partners(id),
    CONSTRAINT fk_point_reward_rules_scope FOREIGN KEY (scope_partner_id) REFERENCES partners(id),
    CONSTRAINT ck_point_reward_rules_points CHECK (points > 0),
    CONSTRAINT ck_point_reward_rules_min_sessions CHECK (min_sessions IS NULL OR min_sessions > 0)
);
CREATE INDEX IF NOT EXISTS idx_point_reward_rules_root ON point_reward_rules (root_partner_id);

-- Mỗi lần thưởng một dòng. UNIQUE (luật, bé, kỳ): job chạy lại không cộng trùng.
CREATE TABLE IF NOT EXISTS point_reward_grants (
    id                  serial PRIMARY KEY,
    root_partner_id     integer      NOT NULL,
    rule_id             integer      NOT NULL,
    student_id          integer      NOT NULL,
    parent_id           integer      NOT NULL,
    wallet_id           integer      NOT NULL,
    -- "2026-09" (đi học đủ tháng) hoặc "sub-<id>" (nộp bài).
    period_key          varchar(40)  NOT NULL,
    points              integer      NOT NULL,
    ledger_entry_id     integer,
    note                varchar(300),
    created_at          timestamp    NOT NULL,
    updated_at          timestamp,
    CONSTRAINT fk_point_reward_grants_rule FOREIGN KEY (rule_id) REFERENCES point_reward_rules(id),
    CONSTRAINT fk_point_reward_grants_wallet FOREIGN KEY (wallet_id) REFERENCES point_wallets(id),
    CONSTRAINT ux_point_reward_grants_once UNIQUE (rule_id, student_id, period_key)
);
CREATE INDEX IF NOT EXISTS idx_point_reward_grants_root_time ON point_reward_grants (root_partner_id, created_at);
CREATE INDEX IF NOT EXISTS idx_point_reward_grants_student_time ON point_reward_grants (student_id, created_at);
