-- Phase 2: việc hằng ngày, log nhanh, hộp thư, soạn thư 1-1. Chỉ thêm cột (nullable hoặc có default) và chỉ mục để rollback an toàn.
-- Số V104_15 là tạm: kiểm flyway_schema_history trên prod trước khi merge.

-- ── Việc ────────────────────────────────────────────────────────────────────────────────────────────────────────────
ALTER TABLE crm_tasks ADD COLUMN type VARCHAR(10) NOT NULL DEFAULT 'OTHER';
ALTER TABLE crm_tasks ADD COLUMN source VARCHAR(12) NOT NULL DEFAULT 'MANUAL';
-- Thư khách trả lời sinh ra việc này (source = REPLY). Thư bị xoá thì việc vẫn còn.
ALTER TABLE crm_tasks ADD COLUMN source_message_id INTEGER REFERENCES crm_messages(id) ON DELETE SET NULL;
ALTER TABLE crm_tasks ADD COLUMN completed_by_user_id INTEGER REFERENCES users(id);
ALTER TABLE crm_tasks ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT now();
UPDATE crm_tasks SET updated_at = COALESCE(done_at, created_at);
ALTER TABLE crm_tasks ADD CONSTRAINT ck_crm_tasks_type CHECK (type IN ('CALL', 'ZALO', 'EMAIL', 'MEETING', 'OTHER'));
ALTER TABLE crm_tasks ADD CONSTRAINT ck_crm_tasks_source CHECK (source IN ('MANUAL', 'QUICK_LOG', 'REPLY', 'SEQUENCE'));
-- "Hôm nay" và đếm quá hạn chỉ đọc việc còn mở của một người, theo hạn.
CREATE INDEX idx_crm_tasks_assignee_open ON crm_tasks (assignee_user_id, due_at) WHERE done_at IS NULL;
CREATE INDEX idx_crm_tasks_contact_open ON crm_tasks (contact_id) WHERE done_at IS NULL;
-- Một thư khách trả lời chỉ sinh một việc, dù webhook chạy lại.
CREATE UNIQUE INDEX uq_crm_tasks_reply_message ON crm_tasks (source_message_id) WHERE source = 'REPLY' AND source_message_id IS NOT NULL;

-- ── Ghi chú / log nhanh ─────────────────────────────────────────────────────────────────────────────────────────────
ALTER TABLE crm_notes ADD COLUMN outcome VARCHAR(30);
ALTER TABLE crm_notes ADD COLUMN duration_seconds INTEGER;
-- Bấm Lưu hai lần (mạng chậm, bấm đúp) chỉ ghi một lần: khoá theo người viết.
ALTER TABLE crm_notes ADD COLUMN client_request_id VARCHAR(64);
CREATE UNIQUE INDEX uq_crm_notes_client_request ON crm_notes (author_user_id, client_request_id) WHERE client_request_id IS NOT NULL;

-- ── Khách ───────────────────────────────────────────────────────────────────────────────────────────────────────────
-- HMAC của SĐT đã chuẩn hoá E.164 (PhoneBlindIndex): tìm khách trùng mà không giải mã cột phone.
ALTER TABLE crm_contacts ADD COLUMN phone_hash VARCHAR(64);
CREATE INDEX idx_crm_contacts_phone_hash ON crm_contacts (phone_hash) WHERE phone_hash IS NOT NULL;
-- Lần cuối khách trả lời (thư thật, không tính thư tự động).
ALTER TABLE crm_contacts ADD COLUMN last_replied_at TIMESTAMP;

-- ── Thư ─────────────────────────────────────────────────────────────────────────────────────────────────────────────
-- Gửi lại cùng một yêu cầu (bấm đúp, mạng chập) trả lại đúng thư đã xếp hàng thay vì gửi hai lần.
ALTER TABLE crm_messages ADD COLUMN client_request_id VARCHAR(64);
CREATE UNIQUE INDEX uq_crm_messages_client_request ON crm_messages (sent_by_user_id, client_request_id) WHERE client_request_id IS NOT NULL;
-- Hẹn giờ gửi (outbox đọc next_attempt_at); lưu lại để màn hình hiện "hẹn lúc ..." và cho phép huỷ.
ALTER TABLE crm_messages ADD COLUMN scheduled_at TIMESTAMP;
ALTER TABLE crm_messages ADD COLUMN references_header TEXT;
-- Thư đến mà thư đi này trả lời: để đóng thư gốc và việc "Trả lời khách" khi thư thật sự được gửi (và mở lại nếu huỷ).
ALTER TABLE crm_messages ADD COLUMN reply_to_message_id INTEGER REFERENCES crm_messages(id) ON DELETE SET NULL;
ALTER TABLE crm_messages ADD COLUMN channel VARCHAR(10) NOT NULL DEFAULT 'EMAIL';
ALTER TABLE crm_messages ADD CONSTRAINT ck_crm_messages_channel CHECK (channel IN ('EMAIL'));
-- Thêm CANCELLED vào trạng thái thư (Hoàn tác và huỷ thư hẹn giờ).
ALTER TABLE crm_messages DROP CONSTRAINT crm_messages_status_check;
ALTER TABLE crm_messages ADD CONSTRAINT crm_messages_status_check
    CHECK (status IN ('QUEUED', 'SENT', 'DELIVERED', 'BOUNCED', 'COMPLAINED', 'FAILED', 'RECEIVED', 'CANCELLED'));
-- Hộp thư: đã đọc (mở xem) và đã xong (đã xử lý) là hai việc khác nhau.
ALTER TABLE crm_messages ADD COLUMN read_at TIMESTAMP;
ALTER TABLE crm_messages ADD COLUMN read_by INTEGER REFERENCES users(id);
ALTER TABLE crm_messages ADD COLUMN done_at TIMESTAMP;
ALTER TABLE crm_messages ADD COLUMN done_by INTEGER REFERENCES users(id);
-- Thư đến cũ hơn 7 ngày và thư tự động coi như đã đọc và đã xong, để ngày đầu bật không có hàng nghìn thư "chưa đọc".
UPDATE crm_messages SET read_at = COALESCE(sent_at, created_at), done_at = COALESCE(sent_at, created_at)
WHERE direction = 'IN' AND (from_address = 'inbound-auto' OR COALESCE(sent_at, created_at) < now() - interval '7 days');
CREATE INDEX idx_crm_messages_inbox_open ON crm_messages (contact_id, created_at DESC) WHERE direction = 'IN' AND done_at IS NULL;
-- Thư hẹn giờ chưa tới hạn (cho nút Huỷ và danh sách "đã hẹn").
CREATE INDEX idx_crm_messages_scheduled ON crm_messages (sent_by_user_id, scheduled_at) WHERE scheduled_at IS NOT NULL AND status = 'QUEUED';
