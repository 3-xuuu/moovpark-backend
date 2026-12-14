-- Talent: gói "Lên trang chủ" (docs/TALENT_HOT_JOBS_REVIEW.md D1): 24 suất cùng lúc, 300 Credits / 7 ngày, đã gồm Đẩy top.
-- Hết suất thì xếp hàng (WAITING); trừ Credits lúc được cấp suất, không giữ tiền trước (ví không hoàn tiền).

ALTER TABLE talent_wallet_ledger DROP CONSTRAINT IF EXISTS ck_talent_ledger_type;
ALTER TABLE talent_wallet_ledger ADD CONSTRAINT ck_talent_ledger_type CHECK (
    entry_type IN ('TOPUP', 'FEE', 'FEE_REVERSAL', 'EXTRA_POST', 'BOOST', 'UNLOCK_CONTACT', 'HOME_SLOT', 'EXPIRY'));
ALTER TABLE talent_wallet_ledger DROP CONSTRAINT IF EXISTS ck_talent_ledger_sign;
ALTER TABLE talent_wallet_ledger ADD CONSTRAINT ck_talent_ledger_sign CHECK (
    (entry_type IN ('FEE', 'EXTRA_POST', 'BOOST', 'UNLOCK_CONTACT', 'HOME_SLOT', 'EXPIRY') AND amount < 0)
    OR (entry_type IN ('TOPUP', 'FEE_REVERSAL') AND amount > 0));
ALTER TABLE talent_wallet_ledger DROP CONSTRAINT IF EXISTS ck_talent_ledger_refs;
ALTER TABLE talent_wallet_ledger ADD CONSTRAINT ck_talent_ledger_refs CHECK (
    (entry_type = 'TOPUP' AND invoice_id IS NOT NULL)
    OR (entry_type IN ('FEE', 'FEE_REVERSAL') AND schedule_id IS NOT NULL AND placement_id IS NOT NULL)
    OR entry_type IN ('EXTRA_POST', 'BOOST', 'UNLOCK_CONTACT', 'HOME_SLOT', 'EXPIRY'));

CREATE TABLE talent_home_slots (
    id            SERIAL PRIMARY KEY,
    job_post_id   INTEGER      NOT NULL REFERENCES job_posts (id),
    partner_id    INTEGER      NOT NULL REFERENCES partners (id),
    status        VARCHAR(12)  NOT NULL,
    queued_at     TIMESTAMP    NOT NULL,
    starts_at     TIMESTAMP,
    ends_at       TIMESTAMP,
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,
    CONSTRAINT ck_home_slot_status CHECK (status IN ('WAITING', 'ACTIVE', 'ENDED', 'CANCELLED')),
    CONSTRAINT ck_home_slot_active_dates CHECK (status <> 'ACTIVE' OR (starts_at IS NOT NULL AND ends_at IS NOT NULL))
);
-- Mỗi tin chỉ một suất đang chờ hoặc đang chạy.
CREATE UNIQUE INDEX ux_home_slot_live_post ON talent_home_slots (job_post_id) WHERE status IN ('WAITING', 'ACTIVE');
CREATE INDEX ix_home_slot_status_queue ON talent_home_slots (status, queued_at);
CREATE INDEX ix_home_slot_partner ON talent_home_slots (partner_id);
