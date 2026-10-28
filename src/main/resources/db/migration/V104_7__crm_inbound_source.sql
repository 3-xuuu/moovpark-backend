-- V104_7 — Khách tạo tự động từ thư đến (người lạ viết tới reply.moovpark.com).
--
-- V104_6 giới hạn crm_contacts.source ở 5 giá trị. Thư đến từ người chưa có trong CRM cần một nguồn riêng để lọc
-- và để biết khách này chưa được xác minh; không dùng IMPORT/MANUAL vì sẽ làm sai nghĩa "ai nhập, từ đâu".
ALTER TABLE crm_contacts DROP CONSTRAINT IF EXISTS crm_contacts_source_check;
ALTER TABLE crm_contacts ADD CONSTRAINT crm_contacts_source_check
    CHECK (source IN ('PARTNER', 'EMPLOYER_INQUIRY', 'WEB_CONTACT', 'IMPORT', 'MANUAL', 'INBOUND'));

-- Tra thư gốc theo Message-ID khi khách trả lời mà địa chỉ Reply-To bị mất (một số hộp thư xoá "+token").
CREATE INDEX IF NOT EXISTS idx_crm_messages_message_id ON crm_messages (message_id) WHERE message_id IS NOT NULL;
