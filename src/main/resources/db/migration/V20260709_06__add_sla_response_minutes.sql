-- Ngưỡng phản hồi (SLA) của một trường, tính bằng phút.
--
-- Dùng cho hai phép đo khác nhau, cùng một lời hứa với phụ huynh:
--   1. Lead vào phễu → lần CHẠM đầu tiên (lead_activities.occurred_at).
--   2. Phụ huynh nhắn → staff trả lời (messages.sent_at).
--
-- WHY để tenant tự đặt thay vì hằng số: trường mầm non trực hotline cả ngày và
-- trung tâm luyện thi trả lời theo ca không thể chung một con số. NULL = dùng mặc
-- định trong code (120 phút) — không backfill, vì "chưa đặt" khác "đặt bằng 120".
--
-- PostgreSQL.

ALTER TABLE partners ADD COLUMN IF NOT EXISTS sla_response_minutes INTEGER;
