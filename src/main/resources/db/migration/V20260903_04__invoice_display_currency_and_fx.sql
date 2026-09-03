-- ============================================================================
-- V20260903_04: Tách "tiền NIÊM YẾT" khỏi "tiền THỰC THU" trên invoice subscription.
--
-- BỐI CẢNH: từ 2026-09-03 mọi checkout subscription đi qua VNPAY (Stripe chưa lên
-- live được vì chưa có pháp nhân nước ngoài). VNPAY chỉ nhận vnp_CurrCode = "VND",
-- trong khi giá quốc tế niêm yết bằng USD ($99/tháng).
--
-- VÌ SAO KHÔNG chỉ đổi `currency` sang USD rồi thôi?
--   PaymentServiceImpl.verifyAmount() so sánh THẲNG total_amount với số tiền VNPAY
--   báo đã trả (đơn vị VND). Nếu total_amount giữ 9900 (USD cents) còn VNPAY báo
--   2574000 thì mọi đơn quốc tế rơi vào nhánh "Amount mismatch" → đánh FAILED oan
--   dù khách đã trả tiền thật. Nên: total_amount/currency = TIỀN THỰC THU (VND),
--   display_* = TIỀN NIÊM YẾT (USD), fx_rate = tỷ giá đã dùng.
--
-- VÌ SAO snapshot fx_rate thay vì đọc lại config khi cần?
--   Tỷ giá trong config sẽ đổi theo quý. Hoá đơn phát hành tháng 9 phải tái lập
--   được y nguyên vào tháng 12 — không được phụ thuộc giá trị config lúc đọc.
--
-- AN TOÀN: 3 cột đều NULLABLE, không backfill. Đơn cũ (VN trả VND, hoặc đơn Stripe
-- cũ trả SGD) để NULL = "giá niêm yết trùng tiền thực thu", đúng ngữ nghĩa lịch sử.
-- ============================================================================

ALTER TABLE invoice_subscriptions
    ADD COLUMN IF NOT EXISTS display_currency VARCHAR(10),
    ADD COLUMN IF NOT EXISTS display_amount   NUMERIC(18, 0),
    ADD COLUMN IF NOT EXISTS fx_rate          NUMERIC(18, 6);

COMMENT ON COLUMN invoice_subscriptions.display_currency IS
    'Tien te NIEM YET cho khach (USD voi khach quoc te). NULL = trung currency thuc thu.';
COMMENT ON COLUMN invoice_subscriptions.display_amount IS
    'So tien NIEM YET, don vi nho nhat cua display_currency (9900 = $99.00).';
COMMENT ON COLUMN invoice_subscriptions.fx_rate IS
    'Ty gia da dung luc tao don: 1 display_currency = ? VND. Snapshot, khong suy lai tu config.';
