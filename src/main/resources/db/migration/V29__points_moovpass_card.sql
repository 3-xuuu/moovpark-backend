-- V29 — Ví điểm, đợt W6 (docs/WALLET_POINTS_PLAN.md §7.12): thẻ MoovPass và điểm.
--
-- 1. Con tiêu bằng thẻ MoovPass (Q10): lễ tân quét QR tĩnh của thẻ, trừ vào ví của phụ huynh. QR tĩnh ai chụp được
--    là dùng được, nên mặc định TẮT; phụ huynh tự bật từng thẻ và đặt hạn mức điểm mỗi ngày.
-- 2. Trả yêu cầu nạp buổi MoovPass bằng điểm: đơn điểm gắn với yêu cầu nạp buổi (mỗi yêu cầu tối đa một đơn).
--
-- Không dùng khối DO $$ ... $$ (xem V8): ScriptUtils của Spring cắt câu lệnh theo dấu chấm phẩy.

CREATE TABLE IF NOT EXISTS point_card_settings (
    id                  serial PRIMARY KEY,
    moov_pass_key_id    integer     NOT NULL,
    wallet_id           integer     NOT NULL,
    enabled             boolean     DEFAULT false NOT NULL,
    daily_limit_points  integer     NOT NULL,
    updated_by_user_id  integer,
    created_at          timestamp,
    updated_at          timestamp,
    CONSTRAINT fk_point_card_settings_key FOREIGN KEY (moov_pass_key_id) REFERENCES moov_pass_keys(id),
    CONSTRAINT fk_point_card_settings_wallet FOREIGN KEY (wallet_id) REFERENCES point_wallets(id),
    CONSTRAINT ux_point_card_settings_key UNIQUE (moov_pass_key_id),
    CONSTRAINT ck_point_card_settings_limit CHECK (daily_limit_points > 0)
);

-- Đơn trừ bằng thẻ: pay_token_id NULL, moov_pass_key_id = thẻ. Hạn mức ngày cộng theo cột này.
ALTER TABLE point_orders ADD COLUMN IF NOT EXISTS moov_pass_key_id integer;
ALTER TABLE point_orders
    ADD CONSTRAINT fk_point_orders_card FOREIGN KEY (moov_pass_key_id) REFERENCES moov_pass_keys(id);
CREATE INDEX IF NOT EXISTS idx_point_orders_card_day
    ON point_orders (moov_pass_key_id, created_at)
    WHERE moov_pass_key_id IS NOT NULL;

-- Đơn trả yêu cầu nạp buổi MoovPass. UNIQUE: một yêu cầu không bị trả bằng điểm hai lần.
ALTER TABLE point_orders ADD COLUMN IF NOT EXISTS moov_pass_topup_request_id integer;
ALTER TABLE point_orders
    ADD CONSTRAINT fk_point_orders_mp_topup FOREIGN KEY (moov_pass_topup_request_id) REFERENCES moov_pass_topup_requests(id);
CREATE UNIQUE INDEX IF NOT EXISTS ux_point_orders_mp_topup
    ON point_orders (moov_pass_topup_request_id)
    WHERE moov_pass_topup_request_id IS NOT NULL;
