-- CRM v2, phase 0.1: hàng đợi gửi thư hai luồng, thư lỗi không kẹt mãi, huỷ chiến dịch không đè lên thư đang gửi.
-- Chỉ THÊM cột và index (cột mới đều nullable): bản app cũ vẫn chạy được trên schema này nếu phải rollback.

ALTER TABLE crm_messages
    -- Lúc một lần chạy outbox giành được thư. Còn trong hạn thuê (5 phút) nghĩa là thư đang được gửi:
    -- huỷ chiến dịch phải để yên những thư này, nếu không trạng thái "đã huỷ" sẽ nói sai về một thư thật ra đã đi.
    ADD COLUMN claimed_at   TIMESTAMP,
    -- Mã lý do thư FAILED (MAX_ATTEMPTS, PROVIDER_REJECTED, CAMPAIGN_CANCELLED, SUPPRESSED, ...). last_error giữ câu
    -- chữ cho người đọc; mã này cho thống kê và cho API phân biệt "bị huỷ" / "bị chặn" / "gửi lỗi".
    ADD COLUMN failure_code VARCHAR(40);

ALTER TABLE crm_campaigns
    ADD COLUMN started_at           TIMESTAMP,
    ADD COLUMN completed_at         TIMESTAMP,
    ADD COLUMN cancelled_at         TIMESTAMP,
    ADD COLUMN cancelled_by_user_id INTEGER REFERENCES users(id);

-- Luồng ưu tiên: thư 1-1 (và thư của chuỗi sau này) lấy theo thứ tự id, không phải xếp sau cả nghìn thư chiến dịch.
CREATE INDEX idx_crm_messages_outbox_priority ON crm_messages (id)
    WHERE status = 'QUEUED' AND campaign_id IS NULL;
-- Luồng chiến dịch: gửi theo giới hạn mỗi phút / mỗi ngày.
CREATE INDEX idx_crm_messages_outbox_campaign ON crm_messages (id)
    WHERE status = 'QUEUED' AND campaign_id IS NOT NULL;
-- Đếm thư đã gửi trong một khoảng thời gian: giới hạn của chiến dịch và cầu dao deliverability chạy mỗi vài giây.
CREATE INDEX idx_crm_messages_out_sent ON crm_messages (sent_at)
    WHERE direction = 'OUT' AND sent_at IS NOT NULL;

-- Thư FAILED cũ: suy ra mã từ đúng câu lỗi bản cũ ghi. Các câu khác không suy ra được thì để NULL, không đoán.
UPDATE crm_messages SET failure_code = 'CAMPAIGN_CANCELLED'
WHERE status = 'FAILED' AND last_error = 'Chiến dịch đã bị huỷ';
UPDATE crm_messages SET failure_code = 'SUPPRESSED'
WHERE status = 'FAILED' AND last_error = 'Khách đã huỷ đăng ký hoặc bị chặn trước khi gửi';

-- Chiến dịch đã chạy ở bản cũ: mốc bắt đầu/kết thúc lấy gần đúng từ giờ gửi thư, để báo cáo không bị trống.
UPDATE crm_campaigns c
SET started_at = (SELECT MIN(m.sent_at) FROM crm_messages m WHERE m.campaign_id = c.id)
WHERE c.status IN ('QUEUED', 'DONE');
UPDATE crm_campaigns c
SET completed_at = (SELECT MAX(m.sent_at) FROM crm_messages m WHERE m.campaign_id = c.id)
WHERE c.status = 'DONE';
