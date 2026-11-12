-- Phase E: WhatsApp Cloud API vào Hộp thư. Chỉ thêm cột/bảng mới và nới CHECK để rollback an toàn.
-- Số V146 lấy sau V145; kiểm flyway_schema_history trên prod trước khi merge.

-- Số WhatsApp (wa_id) của khách để ghép tin đến. Duy nhất: một số là một khách.
ALTER TABLE crm_contacts ADD COLUMN whatsapp_user_id VARCHAR(40);
CREATE UNIQUE INDEX uq_crm_contacts_whatsapp_user ON crm_contacts (whatsapp_user_id) WHERE whatsapp_user_id IS NOT NULL;

-- Kênh tin: thêm WHATSAPP (V104_16 mới chỉ cho EMAIL/ZALO).
ALTER TABLE crm_messages DROP CONSTRAINT ck_crm_messages_channel;
ALTER TABLE crm_messages ADD CONSTRAINT ck_crm_messages_channel CHECK (channel IN ('EMAIL', 'ZALO', 'WHATSAPP'));
-- Tìm tin WhatsApp đến gần nhất của một khách (cửa sổ 24 giờ trả lời).
CREATE INDEX idx_crm_messages_whatsapp_in ON crm_messages (contact_id, created_at DESC)
    WHERE channel = 'WHATSAPP' AND direction = 'IN';

-- Việc "Trả lời khách" sinh từ tin WhatsApp.
ALTER TABLE crm_tasks DROP CONSTRAINT ck_crm_tasks_type;
ALTER TABLE crm_tasks ADD CONSTRAINT ck_crm_tasks_type CHECK (type IN ('CALL', 'ZALO', 'EMAIL', 'MEETING', 'OTHER', 'WHATSAPP'));

-- Rollback: xoá hai chỉ mục, trả CHECK về EMAIL/ZALO (và task bỏ WHATSAPP), rồi xoá cột whatsapp_user_id.
-- Chỉ rollback sau khi đã xử lý hết tin WHATSAPP còn trong crm_messages.
