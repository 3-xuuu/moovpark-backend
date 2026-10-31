-- CRM phase Q.3 + Q.4: báo cáo từng chiến dịch (ai nhận, ai chưa, vì sao) và mẫu thư có khung thương hiệu.
-- Chỉ THÊM cột (nullable hoặc có default) và bảng mới: bản app cũ vẫn chạy được trên schema này nếu phải rollback.

-- Hàm tạm để đọc JSON trong crm_events.payload: dòng nào hỏng thì trả NULL thay vì làm hỏng cả migration.
CREATE FUNCTION pg_temp.try_jsonb(t text) RETURNS jsonb AS $$
BEGIN
    RETURN t::jsonb;
EXCEPTION WHEN others THEN
    RETURN NULL;
END
$$ LANGUAGE plpgsql IMMUTABLE;

-- ───────────────────────── Q.3: mốc thời gian và lý do của từng thư ─────────────────────────
ALTER TABLE crm_messages
    -- Trước đây chỉ có sent_at/opened_at/clicked_at; các mốc còn lại nằm rải trong crm_events và không đọc được theo thư.
    ADD COLUMN delivered_at   TIMESTAMP,
    ADD COLUMN delayed_at     TIMESTAMP,
    ADD COLUMN bounced_at     TIMESTAMP,
    ADD COLUMN complained_at  TIMESTAMP,
    ADD COLUMN failed_at      TIMESTAMP,
    -- Lúc khách trả lời thư này (thư tự động như vắng mặt không tính).
    ADD COLUMN replied_at     TIMESTAMP,
    -- Mã lý do KHÔNG nhận được, xem CrmDeliveryReasonClassifier. Thư lỗi do outbox dùng failure_code thay cho cột này.
    ADD COLUMN reason_code    VARCHAR(40),
    -- subType do Resend báo (General, NoEmail, MailboxFull, MessageTooLarge, ContentRejected, AttachmentRejected).
    ADD COLUMN bounce_subtype VARCHAR(40),
    -- Câu chữ nhà cung cấp trả về, đã che địa chỉ email. Chỉ để người vận hành tra, không dùng để phân loại.
    ADD COLUMN provider_detail VARCHAR(500),
    -- Phần sau @ của người nhận (gmail.com...). Email mã hoá nên không thể GROUP BY trực tiếp; ghi sẵn lúc xếp hàng.
    ADD COLUMN recipient_domain VARCHAR(255);

-- Danh sách người nhận lọc theo trạng thái trong một chiến dịch.
CREATE INDEX idx_crm_messages_campaign_status ON crm_messages (campaign_id, status) WHERE campaign_id IS NOT NULL;

-- Số khớp bộ lọc và số khách không được gửi, ghi một lần lúc tạo chiến dịch. NULL ở chiến dịch tạo trước đợt này.
ALTER TABLE crm_campaigns
    ADD COLUMN matching_count INTEGER,
    ADD COLUMN excluded_count INTEGER;

-- Khách khớp bộ lọc nhưng KHÔNG được đưa vào chiến dịch, và lý do. Trước đây chỉ đếm ở bước xem trước rồi mất.
CREATE TABLE crm_campaign_exclusions (
    campaign_id INTEGER NOT NULL REFERENCES crm_campaigns(id) ON DELETE CASCADE,
    contact_id  INTEGER NOT NULL REFERENCES crm_contacts(id) ON DELETE CASCADE,
    reason_code VARCHAR(40) NOT NULL,
    -- Email lưu mã hoá nên không lọc theo domain bằng SQL được; ghi domain lúc tạo chiến dịch để báo cáo lọc và xuất CSV.
    recipient_domain VARCHAR(255),
    created_at  TIMESTAMP NOT NULL DEFAULT now(),
    PRIMARY KEY (campaign_id, contact_id)
);
CREATE INDEX idx_crm_campaign_exclusions_reason ON crm_campaign_exclusions (campaign_id, reason_code);

-- Backfill mốc thời gian từ nhật ký sự kiện webhook (sự kiện sớm nhất của từng loại cho từng thư).
UPDATE crm_messages m SET delivered_at = e.t
FROM (SELECT message_id, MIN(occurred_at) AS t FROM crm_events WHERE type = 'email.delivered' AND message_id IS NOT NULL GROUP BY message_id) e
WHERE e.message_id = m.id;

UPDATE crm_messages m SET delayed_at = e.t
FROM (SELECT message_id, MIN(occurred_at) AS t FROM crm_events WHERE type = 'email.delivery_delayed' AND message_id IS NOT NULL GROUP BY message_id) e
WHERE e.message_id = m.id;

UPDATE crm_messages m SET bounced_at = e.t
FROM (SELECT message_id, MIN(occurred_at) AS t FROM crm_events WHERE type IN ('email.bounced', 'email.suppressed') AND message_id IS NOT NULL GROUP BY message_id) e
WHERE e.message_id = m.id AND m.status = 'BOUNCED';

UPDATE crm_messages m SET complained_at = e.t
FROM (SELECT message_id, MIN(occurred_at) AS t FROM crm_events WHERE type = 'email.complained' AND message_id IS NOT NULL GROUP BY message_id) e
WHERE e.message_id = m.id AND m.status = 'COMPLAINED';

UPDATE crm_messages m SET failed_at = e.t
FROM (SELECT message_id, MIN(occurred_at) AS t FROM crm_events WHERE type = 'email.failed' AND message_id IS NOT NULL GROUP BY message_id) e
WHERE e.message_id = m.id AND m.status = 'FAILED';

-- subType của bounce nằm trong payload đã rút gọn ({type, email_id, bounce:{type, subType, message}}).
UPDATE crm_messages m SET bounce_subtype = LEFT(e.sub, 40)
FROM (SELECT DISTINCT ON (message_id) message_id, pg_temp.try_jsonb(payload) -> 'bounce' ->> 'subType' AS sub
      FROM crm_events WHERE type = 'email.bounced' AND message_id IS NOT NULL
      ORDER BY message_id, occurred_at DESC) e
WHERE e.message_id = m.id AND e.sub IS NOT NULL;

-- Khách đã trả lời: gắn vào thư gốc qua Message-ID (thư tự động không tính là trả lời).
UPDATE crm_messages o SET replied_at = r.t
FROM (SELECT in_reply_to, MIN(sent_at) AS t FROM crm_messages
      WHERE direction = 'IN' AND in_reply_to IS NOT NULL AND from_address <> 'inbound-auto'
      GROUP BY in_reply_to) r
WHERE o.direction = 'OUT' AND o.message_id = r.in_reply_to;

-- Mã lý do cho thư bounce/lỗi cũ, theo đúng phần "không cần mã SMTP" của CrmDeliveryReasonClassifier
-- (thư cũ không có diagnosticCode). Thư lỗi do outbox giữ failure_code.
UPDATE crm_messages SET reason_code = CASE
    WHEN failure_code IN ('MAX_ATTEMPTS', 'PROVIDER_REJECTED', 'CAMPAIGN_CANCELLED', 'SUPPRESSED') THEN failure_code
    WHEN bounce_type = 'Suppressed' THEN 'SUPPRESSED'
    WHEN lower(bounce_subtype) = 'noemail' THEN 'MAILBOX_NOT_FOUND'
    WHEN lower(bounce_subtype) = 'mailboxfull' THEN 'MAILBOX_FULL'
    WHEN lower(bounce_subtype) = 'messagetoolarge' THEN 'MESSAGE_TOO_LARGE'
    WHEN lower(bounce_subtype) IN ('contentrejected', 'attachmentrejected') THEN 'CONTENT_REJECTED'
    WHEN bounce_type = 'Transient' THEN 'TEMPORARY'
    WHEN status = 'BOUNCED' THEN 'UNKNOWN'
    ELSE 'PROVIDER_REJECTED'
END
WHERE direction = 'OUT' AND status IN ('BOUNCED', 'FAILED');

-- ───────────────────────── Q.4: khung thương hiệu của mẫu thư ─────────────────────────
ALTER TABLE crm_templates
    -- LETTER: thư 1:1 như người viết; NEWSLETTER: bản tin có header, hero, nút, chân thư.
    ADD COLUMN layout         VARCHAR(20) NOT NULL DEFAULT 'LETTER',
    -- Ngôn ngữ của mẫu (vi, en...). group_key nối các bản ngôn ngữ của cùng một mẫu.
    ADD COLUMN locale         VARCHAR(10),
    ADD COLUMN group_key      VARCHAR(60),
    ADD COLUMN preheader      VARCHAR(160),
    ADD COLUMN hero_image_url VARCHAR(500),
    ADD COLUMN hero_alt       VARCHAR(200),
    ADD COLUMN cta_label      VARCHAR(80),
    ADD COLUMN cta_url        VARCHAR(500),
    ADD CONSTRAINT ck_crm_templates_layout CHECK (layout IN ('LETTER', 'NEWSLETTER'));

UPDATE crm_templates SET layout = 'NEWSLETTER' WHERE kind = 'CAMPAIGN';

-- ───────────────────────── Q.2: sắp xếp danh sách khách theo ngày tạo ─────────────────────────
CREATE INDEX idx_crm_contacts_created ON crm_contacts (created_at DESC, id);
