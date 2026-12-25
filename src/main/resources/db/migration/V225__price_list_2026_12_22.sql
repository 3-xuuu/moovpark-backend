-- Bảng giá 22/12/2026 (chủ dự án chốt 25/12): giá VND gói Professional, dung lượng lưu trữ, phí tuyển gia sư theo Point.

-- 1. Gói Professional: 5.000.000đ/tháng, 50.000.000đ/năm; thêm chi nhánh hoặc 500 học viên 2.500.000đ/tháng (giá niêm yết, đang giảm 50%).
--    Giá USD không đổi. Bảng chỉ ghi thêm: đóng dòng đang chạy rồi chép sang dòng mới, hoá đơn cũ vẫn trỏ đúng giá lúc mua.
WITH closed AS (
    UPDATE plan_pricing pp
    SET valid_to = LOCALTIMESTAMP
    FROM subscription_plans p
    WHERE p.id = pp.plan_id AND p.code = 'PROFESSIONAL'
      AND pp.valid_from <= LOCALTIMESTAMP AND (pp.valid_to IS NULL OR pp.valid_to > LOCALTIMESTAMP)
    RETURNING pp.*
), latest AS (
    SELECT * FROM closed ORDER BY valid_from DESC, id DESC LIMIT 1
)
INSERT INTO plan_pricing (
    plan_id, base_price_vnd, base_price_sgd_cents, base_price_eur_cents,
    extra_partner_price_vnd, extra_partner_price_sgd_cents, extra_partner_price_eur_cents,
    student_block_price_vnd, student_block_price_sgd_cents, student_block_price_eur_cents,
    yearly_price_vnd, yearly_price_sgd_cents, yearly_price_eur_cents,
    discount_percent, yearly_discount_percent, valid_from, valid_to, note, created_at)
SELECT plan_id, 5000000, base_price_sgd_cents, base_price_eur_cents,
       2500000, extra_partner_price_sgd_cents, extra_partner_price_eur_cents,
       2500000, student_block_price_sgd_cents, student_block_price_eur_cents,
       50000000, yearly_price_sgd_cents, yearly_price_eur_cents,
       discount_percent, yearly_discount_percent, LOCALTIMESTAMP, NULL, 'Bảng giá 22/12/2026', LOCALTIMESTAMP
FROM latest;

-- 2. Lưu trữ: Dùng thử 0,5 GB, Professional 10 GB. Quá trần chỉ chặn tải lên thêm, không xoá file.
UPDATE plan_limits l SET max_storage_mb = v.mb, updated_at = LOCALTIMESTAMP
FROM subscription_plans p, (VALUES ('TRIAL', 512), ('PROFESSIONAL', 10240)) AS v(code, mb)
WHERE p.id = l.plan_id AND p.code = v.code;

-- 3. Phí tuyển gia sư: số Point cố định mỗi buổi dạy (15 Point = 15.000đ hoặc 0,75 USD), thay cho 5% lương buổi.
--    Áp cho cả gia sư đang giao; mức 0% cũ (miễn phí) giữ là 0 Point. Cột fee_rate_bps để lại, không dùng nữa.
ALTER TABLE talent_fee_rates ADD COLUMN fee_points integer;
UPDATE talent_fee_rates SET fee_points = CASE WHEN fee_rate_bps = 0 THEN 0 ELSE 15 END;
ALTER TABLE talent_fee_rates ALTER COLUMN fee_points SET NOT NULL;
ALTER TABLE talent_fee_rates ALTER COLUMN fee_rate_bps DROP NOT NULL;
-- Trên 500 Point (500.000đ một buổi) gần như chắc chắn là gõ nhầm.
ALTER TABLE talent_fee_rates ADD CONSTRAINT ck_talent_fee_rates_points CHECK (fee_points BETWEEN 0 AND 500);

ALTER TABLE talent_placements ADD COLUMN fee_points integer;
UPDATE talent_placements SET fee_points = CASE WHEN fee_rate_bps = 0 THEN 0 ELSE 15 END;
ALTER TABLE talent_placements ALTER COLUMN fee_points SET NOT NULL;
ALTER TABLE talent_placements ALTER COLUMN fee_rate_bps DROP NOT NULL;
ALTER TABLE talent_placements ADD CONSTRAINT ck_talent_placements_points CHECK (fee_points BETWEEN 0 AND 500);
