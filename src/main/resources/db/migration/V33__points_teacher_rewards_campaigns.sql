-- V33 — Ví điểm W6 đợt 3 (docs/WALLET_POINTS_PLAN.md §7.14): giáo viên thưởng tay, chiến dịch thưởng khi nạp, thưởng theo
-- điểm chấm bài.
--
-- Không dùng khối DO $$ ... $$ (xem V8): ScriptUtils của Spring cắt câu lệnh theo dấu chấm phẩy.

-- ─── 1. Giáo viên thưởng tay ───────────────────────────────────────────────────────────────
-- Hạn mức điểm mỗi giáo viên mỗi tháng (NULL = tắt tính năng) và tối đa mỗi lần thưởng.
ALTER TABLE point_programs ADD COLUMN IF NOT EXISTS teacher_reward_monthly_points integer;
ALTER TABLE point_programs ADD COLUMN IF NOT EXISTS teacher_reward_max_points integer;
ALTER TABLE point_programs ADD CONSTRAINT ck_point_programs_teacher_monthly
    CHECK (teacher_reward_monthly_points IS NULL OR teacher_reward_monthly_points > 0);
ALTER TABLE point_programs ADD CONSTRAINT ck_point_programs_teacher_max
    CHECK (teacher_reward_max_points IS NULL OR teacher_reward_max_points > 0);

-- Lần thưởng tay không có luật: rule_id NULL, granted_by_teacher_id = giáo viên. Đúng MỘT trong hai.
ALTER TABLE point_reward_grants ALTER COLUMN rule_id DROP NOT NULL;
ALTER TABLE point_reward_grants ADD COLUMN IF NOT EXISTS granted_by_teacher_id integer;
ALTER TABLE point_reward_grants
    ADD CONSTRAINT fk_point_reward_grants_teacher FOREIGN KEY (granted_by_teacher_id) REFERENCES teachers(id);
ALTER TABLE point_reward_grants
    ADD CONSTRAINT ck_point_reward_grants_source CHECK ((rule_id IS NULL) <> (granted_by_teacher_id IS NULL));
CREATE INDEX IF NOT EXISTS idx_point_reward_grants_teacher_time
    ON point_reward_grants (granted_by_teacher_id, created_at)
    WHERE granted_by_teacher_id IS NOT NULL;

-- ─── 2. Thưởng theo điểm chấm bài ──────────────────────────────────────────────────────────
-- Ngưỡng theo % (điểm chữ / thang 10 / "x/y" đều quy về %). Chỉ dùng cho luật HOMEWORK_SCORE.
ALTER TABLE point_reward_rules ADD COLUMN IF NOT EXISTS min_score_percent integer;
ALTER TABLE point_reward_rules ADD CONSTRAINT ck_point_reward_rules_min_score
    CHECK (min_score_percent IS NULL OR (min_score_percent >= 1 AND min_score_percent <= 100));

-- ─── 3. Chiến dịch thưởng khi nạp ──────────────────────────────────────────────────────────
-- Có hạn rõ ràng (khuyến mại phải có thời gian — NĐ 81/2018). Thưởng thêm theo % điểm nạp HOẶC số điểm cố định;
-- first_topup_only = chỉ lần nạp đầu của ví. Nhiều chiến dịch cùng lúc: lấy cái có lợi nhất, không cộng dồn.
CREATE TABLE IF NOT EXISTS point_topup_campaigns (
    id                  serial PRIMARY KEY,
    root_partner_id     integer       NOT NULL,
    name                varchar(120)  NOT NULL,
    bonus_percent       integer,
    bonus_points        integer,
    first_topup_only    boolean       DEFAULT false NOT NULL,
    starts_at           timestamp     NOT NULL,
    ends_at             timestamp     NOT NULL,
    enabled             boolean       DEFAULT true NOT NULL,
    updated_by_user_id  integer,
    created_at          timestamp,
    updated_at          timestamp,
    CONSTRAINT fk_point_topup_campaigns_root FOREIGN KEY (root_partner_id) REFERENCES partners(id),
    CONSTRAINT ck_point_topup_campaigns_window CHECK (ends_at > starts_at),
    CONSTRAINT ck_point_topup_campaigns_bonus CHECK (
        (bonus_percent IS NOT NULL AND bonus_percent BETWEEN 1 AND 200 AND bonus_points IS NULL)
        OR (bonus_points IS NOT NULL AND bonus_points > 0 AND bonus_percent IS NULL))
);
CREATE INDEX IF NOT EXISTS idx_point_topup_campaigns_root ON point_topup_campaigns (root_partner_id, starts_at);

-- Lần nạp chụp chiến dịch áp lúc TẠO (giá khoá lúc khách chọn gói). bonus_points đã gồm phần chiến dịch.
ALTER TABLE point_topups ADD COLUMN IF NOT EXISTS campaign_id integer;
ALTER TABLE point_topups ADD COLUMN IF NOT EXISTS campaign_bonus_points integer DEFAULT 0 NOT NULL;
ALTER TABLE point_topups
    ADD CONSTRAINT fk_point_topups_campaign FOREIGN KEY (campaign_id) REFERENCES point_topup_campaigns(id);
