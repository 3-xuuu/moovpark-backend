-- Mốc đã bắn nhắc "sắp tới giờ họp" (30' trước meeting_at). NULL = chưa nhắc.
-- Job quét class_meetings có reminder_sent_at NULL + meeting_at trong 30' tới.
ALTER TABLE class_meetings ADD COLUMN reminder_sent_at TIMESTAMP;
