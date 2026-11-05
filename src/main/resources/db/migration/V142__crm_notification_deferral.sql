-- Email thông báo ngoài giờ làm việc của người nhận được HOÃN thay vì gửi ngay; chuông trong app vẫn báo tức thì.
-- email_deferred_at: lúc quyết định hoãn. email_digested_at: lúc nó được gộp vào email tóm tắt sáng (không gộp hai lần).
ALTER TABLE crm_notifications
    ADD COLUMN email_deferred_at TIMESTAMP,
    ADD COLUMN email_digested_at TIMESTAMP;

-- Tóm tắt sáng chỉ đếm các thông báo đã hoãn mà chưa gộp của MỘT người: index riêng cho đúng truy vấn đó.
CREATE INDEX idx_crm_notifications_deferred ON crm_notifications (user_id)
    WHERE email_deferred_at IS NOT NULL AND email_digested_at IS NULL;

-- Giờ nhận tóm tắt sáng theo giờ địa phương của người dùng; NULL = 08:00.
ALTER TABLE crm_user_settings ADD COLUMN digest_at TIME;
