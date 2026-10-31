-- CRM v2, phase 0.3: nhật ký thao tác nhạy cảm, bảng click, loại bounce, huỷ đăng ký theo chiến dịch.
-- Chỉ THÊM cột (nullable) và bảng mới: bản app cũ vẫn chạy được trên schema này nếu phải rollback.

-- Nhật ký riêng của CRM. WHY không dùng AuditLogService của app: nó chỉ ghi request HTTP, bất đồng bộ và có thể rơi
-- bản ghi khi hàng đợi đầy; việc "hiện số điện thoại", đổi đồng ý, xuất file, mở lại cầu dao phải ghi trong CÙNG
-- transaction với thao tác đó, không ghi được thì thao tác không được xảy ra.
CREATE TABLE crm_audit_events (
    id            BIGSERIAL PRIMARY KEY,
    action        VARCHAR(40) NOT NULL,
    contact_id    INTEGER REFERENCES crm_contacts(id) ON DELETE SET NULL,
    campaign_id   INTEGER REFERENCES crm_campaigns(id) ON DELETE SET NULL,
    actor_user_id INTEGER REFERENCES users(id) ON DELETE SET NULL,
    -- JSON dạng chữ, KHÔNG chứa email/SĐT (chỉ lý do, số lượng, giá trị cũ/mới của trường không nhạy cảm).
    detail        TEXT,
    created_at    TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX idx_crm_audit_events_action_time ON crm_audit_events (action, created_at DESC);
CREATE INDEX idx_crm_audit_events_contact ON crm_audit_events (contact_id, created_at DESC) WHERE contact_id IS NOT NULL;
CREATE INDEX idx_crm_audit_events_actor_time ON crm_audit_events (actor_user_id, action, created_at DESC) WHERE actor_user_id IS NOT NULL;

-- Mỗi lượt bấm link trong thư chiến dịch. URL đã bỏ query string (token/PII/UTM nằm ở đó); link huỷ đăng ký có cờ riêng
-- để báo cáo không tính lượt bấm huỷ như một lượt quan tâm.
CREATE TABLE crm_message_clicks (
    id              BIGSERIAL PRIMARY KEY,
    message_id      INTEGER NOT NULL REFERENCES crm_messages(id) ON DELETE CASCADE,
    url             VARCHAR(500) NOT NULL,
    is_unsubscribe  BOOLEAN NOT NULL DEFAULT FALSE,
    clicked_at      TIMESTAMP NOT NULL
);
CREATE INDEX idx_crm_message_clicks_message ON crm_message_clicks (message_id);

ALTER TABLE crm_messages
    -- Permanent / Transient / Undetermined / Suppressed. Cầu dao chỉ tính Permanent: hộp thư đầy tạm thời không làm
    -- hỏng uy tín domain như địa chỉ không tồn tại.
    ADD COLUMN bounce_type     VARCHAR(20),
    -- Lúc khách huỷ đăng ký sau thư chiến dịch NÀY, để số liệu huỷ đúng chiến dịch (trước đây đếm mọi khách đang huỷ).
    ADD COLUMN unsubscribed_at TIMESTAMP;

-- Cầu dao tính theo cửa sổ 7 ngày của mọi thư OUT đã gửi (kể cả 1:1) và đếm riêng bounce/khiếu nại.
CREATE INDEX idx_crm_messages_out_bounced ON crm_messages (sent_at)
    WHERE direction = 'OUT' AND status IN ('BOUNCED', 'COMPLAINED');

-- Thư BOUNCED cũ: chỉ coi là bounce vĩnh viễn khi khách đã bị chặn vì bounce (bản cũ chỉ đặt bounced_at cho bounce
-- vĩnh viễn hoặc suppressed). Còn lại để NULL, không đoán.
UPDATE crm_messages m SET bounce_type = 'Permanent'
FROM crm_contacts c
WHERE m.contact_id = c.id AND m.status = 'BOUNCED' AND m.direction = 'OUT' AND c.bounced_at IS NOT NULL;

-- Khách đã huỷ đăng ký: ghi nhận vào thư chiến dịch gần nhất của họ (không biết chắc thư nào gây ra huỷ).
UPDATE crm_messages m SET unsubscribed_at = c.unsubscribed_at
FROM crm_contacts c,
     (SELECT DISTINCT ON (contact_id) id, contact_id
      FROM crm_messages
      WHERE campaign_id IS NOT NULL
      ORDER BY contact_id, created_at DESC, id DESC) latest
WHERE m.id = latest.id AND c.id = latest.contact_id AND c.unsubscribed_at IS NOT NULL;
