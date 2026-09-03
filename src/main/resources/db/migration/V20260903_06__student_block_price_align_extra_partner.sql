-- ============================================================================
-- V20260903_06: Hạ giá block 500 HS về ngang giá partner phụ ($49 net).
--
-- BỐI CẢNH: V20260903_05 đặt block = 19800 cents list ($198 → net $99). Con số
-- đó xuất phát từ một bảng so sánh ghi NHẦM giá hiện hành là "S$100 net", trong
-- khi giá net thật lúc đó là S$50. Giữ nguyên nghĩa là block tăng gấp đôi trong
-- khi gói chính gần như đứng yên ($120 SGD ≈ $93 → $99), và block ($99) đắt gấp
-- đôi partner phụ ($49) dù partner phụ đã bao gồm sẵn 500 HS.
--
-- SAU MIGRATION NÀY:
--     block 500 HS   list $98 (9800 cents)  → net $49   ← NGANG partner phụ
--     (mọi giá khác GIỮ NGUYÊN y hệt V20260903_05)
--     base   list 4.800.000₫ / $198   → net 2.400.000₫ / $99
--     extra  list 2.000.000₫ /  $98   → net 1.000.000₫ / $49
--     yearly list 48.000.000₫/ $1.980 → net 24.000.000₫/ $990
--     VND của block cũng GIỮ NGUYÊN 2.000.000 list → 1.000.000 net.
--
-- VÌ SAO INSERT ROW MỚI thay vì UPDATE row của V20260903_05?
--   plan_pricing là bảng APPEND-ONLY có chủ đích (javadoc PlanPricing): invoice
--   đã phát hành tham chiếu pricing_id. UPDATE = invoice cũ tự dưng đổi giá.
--   Kể cả row USD mới chạy hôm nay cũng không sửa tại chỗ — nếu đã có ai mua
--   trong khoảng thời gian đó thì đơn của họ phải giữ nguyên giá đã trả.
--
-- AN TOÀN / IDEMPOTENT: chỉ chạy khi row đang hiệu lực CHƯA phải row này
--   (nhận diện qua note). Chạy lại lần 2 = no-op.
-- ============================================================================

-- 1. Đóng row giá đang hiệu lực (nếu chưa phải row block-$49).
UPDATE plan_pricing pp
SET valid_to = NOW()
FROM subscription_plans sp
WHERE pp.plan_id = sp.id
  AND sp.code = 'PROFESSIONAL'
  AND pp.valid_to IS NULL
  AND COALESCE(pp.note, '') NOT LIKE 'USD anchor 2026 r2%';

-- 2. Row mới — chỉ student_block đổi (19800 → 9800), phần còn lại y hệt.
INSERT INTO plan_pricing (
    plan_id,
    base_price_vnd, base_price_sgd_cents,
    extra_partner_price_vnd, extra_partner_price_sgd_cents,
    discount_percent, yearly_discount_percent,
    yearly_price_vnd, yearly_price_sgd_cents,
    student_block_price_vnd, student_block_price_sgd_cents,
    valid_from, valid_to, note, created_at
)
SELECT
    sp.id,
    4800000,  19800,      -- base   → net 2.400.000₫ | $99
    2000000,   9800,      -- extra  → net 1.000.000₫ | $49
    50, 16.67,
    48000000, 198000,     -- yearly → net 24.000.000₫| $990
    2000000,   9800,      -- block  → net 1.000.000₫ | $49   (DUY NHẤT thay đổi)
    NOW(), NULL::timestamp,
    'USD anchor 2026 r2 — block 500 HS ha ve ngang extra partner ($49 net). VN giu nguyen VND.',
    NOW()
FROM subscription_plans sp
WHERE sp.code = 'PROFESSIONAL'
  AND NOT EXISTS (
      SELECT 1 FROM plan_pricing pp
      WHERE pp.plan_id = sp.id AND pp.valid_to IS NULL
  );
