-- ============================================================================
-- V20260903_05: Chuyển giá QUỐC TẾ của gói PROFESSIONAL từ SGD sang USD (anchor C).
--
-- GIÁ MỚI (net = sau promo 50%):
--     tháng          $99      (list $198   = 19800 cents)
--     năm            $990     (list $1.980 = 198000 cents)
--     partner phụ    $49      (list $98    = 9800 cents)
--     block 500 HS   $99      (list $198   = 19800 cents)
--     kiểm chứng: yearly net $990 / 12 = $82,50/tháng — tiết kiệm 16,7% so với trả tháng.
--
-- GIÁ VIỆT NAM GIỮ NGUYÊN 100% (4.800.000₫ list → 2.400.000₫ net, v.v.).
--   Lý do không đổi VN sang USD: (1) Pháp lệnh Ngoại hối cấm niêm yết/thanh toán
--   ngoại tệ giữa hai chủ thể cư trú trên lãnh thổ VN; (2) VNPAY chỉ nhận VND;
--   (3) hoá đơn VAT điện tử bắt buộc thể hiện bằng VND.
--
-- VÌ SAO INSERT ROW MỚI thay vì UPDATE row cũ?
--   plan_pricing là bảng APPEND-ONLY có chủ đích (xem javadoc PlanPricing):
--   invoice đã phát hành tham chiếu pricing_id. UPDATE giá = invoice cũ tự dưng
--   đổi giá → vỡ audit/pháp lý. Đóng row cũ bằng valid_to = NOW() rồi thêm row mới.
--
-- VÌ SAO tên cột vẫn là *_sgd_cents?
--   Đổi tên cột đụng 5 file migration đã chạy prod + 4 entity + ~12 chỗ FE, rủi ro
--   cao mà lợi ích chỉ là thẩm mỹ. Đọc hậu tố _sgd_cents là "đơn vị nhỏ nhất của
--   tiền tệ quốc tế" — xem CurrencyResolver.INTERNATIONAL_CURRENCY.
--
-- AN TOÀN / IDEMPOTENT: chỉ chạy khi row đang hiệu lực CHƯA phải giá USD mới
--   (nhận diện qua note). Chạy lại lần 2 = no-op.
-- ============================================================================

-- 1. Đóng row giá đang hiệu lực (nếu nó chưa phải row USD mới).
UPDATE plan_pricing pp
SET valid_to = NOW()
FROM subscription_plans sp
WHERE pp.plan_id = sp.id
  AND sp.code = 'PROFESSIONAL'
  AND pp.valid_to IS NULL
  AND COALESCE(pp.note, '') NOT LIKE 'USD anchor 2026%';

-- 2. Thêm row giá mới — VND giữ nguyên, quốc tế chuyển sang USD.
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
    4800000,  19800,      -- base    list: 4.800.000₫ | $198   → net 2.400.000₫ | $99
    2000000,   9800,      -- extra   list: 2.000.000₫ |  $98   → net 1.000.000₫ | $49
    50, 16.67,
    48000000, 198000,     -- yearly  list: 48.000.000₫| $1.980 → net 24.000.000₫| $990
    2000000,  19800,      -- block   list: 2.000.000₫ | $198   → net 1.000.000₫ | $99
    NOW(), NULL::timestamp,
    'USD anchor 2026 — quoc te doi SGD sang USD (net $99/mo, $990/yr). VN giu nguyen VND.',
    NOW()
FROM subscription_plans sp
WHERE sp.code = 'PROFESSIONAL'
  AND NOT EXISTS (
      SELECT 1 FROM plan_pricing pp
      WHERE pp.plan_id = sp.id AND pp.valid_to IS NULL
  );
