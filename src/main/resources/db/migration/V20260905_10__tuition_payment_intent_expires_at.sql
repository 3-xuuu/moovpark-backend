-- ============================================================================
-- V20260905_09: tuition_payment_intents.expires_at — Pha 2 (docs/TUITION_PLAN.md
--   §7.3). PH tự khởi tạo payment-intent (khác hẳn staff-driven Pha 0/1) cần
--   dedupe "đã có link PENDING dùng được chưa" trước khi quyết định trả lại
--   link cũ hay tạo link mới — không có cột này thì không tính được "chưa hết
--   hạn", dedupe sai sẽ phát lại 1 link PayOS/VNPAY đã chết cho phụ huynh.
--
-- KHÔNG có CHECK constraint đi kèm (mirror V20260816_03 — bảng này cố ý
-- không CHECK status/source_type, chỉ VARCHAR).
-- ============================================================================

ALTER TABLE tuition_payment_intents
    ADD COLUMN IF NOT EXISTS expires_at TIMESTAMP;
