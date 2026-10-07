-- PayPal cho partner quốc tế (2026-10-07): VN vẫn đi VNPAY (VND), quốc tế đi PayPal (USD,
-- không quy đổi). Lưu cổng đã tạo checkout để job đối soát hỏi đúng cổng, thay vì suy lại
-- theo country của partner.
ALTER TABLE invoice_subscriptions ADD COLUMN payment_provider VARCHAR(20);

-- Backfill: hoá đơn có Stripe session là Stripe, còn lại là VNPAY (cổng duy nhất trước đây).
UPDATE invoice_subscriptions
SET payment_provider = CASE WHEN stripe_session_id IS NOT NULL THEN 'STRIPE' ELSE 'VNPAY' END
WHERE payment_provider IS NULL;

-- Callback PayPal tra invoice theo PayPal order id (lưu ở stripe_session_id) TRƯỚC khi gọi
-- PayPal — token không có trong DB bị chặn ngay, không tốn request ra ngoài.
CREATE INDEX IF NOT EXISTS idx_invoice_sub_provider_ref ON invoice_subscriptions (stripe_session_id);

-- Job đóng đơn PayPal bỏ dở quét theo (payment_status, payment_provider, created_at).
CREATE INDEX IF NOT EXISTS idx_invoice_sub_pending_provider
    ON invoice_subscriptions (payment_provider, created_at) WHERE payment_status = 'PENDING';
