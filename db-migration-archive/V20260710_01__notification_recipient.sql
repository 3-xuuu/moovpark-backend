-- Thông báo nhắm đích một người, thay vì broadcast cả audience.
--
-- Cho tới nay `notifications` chỉ có hai audience — "teacher" và "parent" — và mỗi
-- row là một bản tin gửi cho TOÀN BỘ audience đó trong tenant. Nhân viên trường
-- (school-web) cần thứ khác: "lead vừa được giao cho BẠN" chỉ có nghĩa với đúng một
-- người.
--
-- recipient_user_id NULL = giữ nguyên hành vi cũ (broadcast theo `type`).
-- recipient_user_id có giá trị = chỉ user đó thấy, và chỉ user đó được đánh thức.
ALTER TABLE notifications
    ADD COLUMN recipient_user_id INTEGER NULL;

-- Đường đọc nóng là "notification của tenant này, audience này, dành cho tôi hoặc
-- cho tất cả". Index phủ đúng ba cột đó.
CREATE INDEX IF NOT EXISTS idx_notifications_recipient
    ON notifications (partner_id, type, recipient_user_id);
