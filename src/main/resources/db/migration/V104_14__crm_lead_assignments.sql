-- Phase L: nhận / từ chối / chuyển lead, thông báo, cài đặt người dùng CRM. Chỉ thêm bảng mới và cột nullable để rollback an toàn.
-- Số V104_14 là tạm: kiểm flyway_schema_history trên prod trước khi merge.

-- Mỗi lần gán khách cho một sales là một dòng. PENDING = người nhận chưa bấm Nhận.
CREATE TABLE crm_lead_assignments (
    id           BIGSERIAL PRIMARY KEY,
    contact_id   INTEGER     NOT NULL REFERENCES crm_contacts(id) ON DELETE CASCADE,
    to_user_id   INTEGER     NOT NULL REFERENCES users(id),
    from_user_id INTEGER     REFERENCES users(id),
    via          VARCHAR(12) NOT NULL,
    status       VARCHAR(12) NOT NULL,
    reason_code  VARCHAR(30),
    reason_text  VARCHAR(500),
    -- Lần gán thứ mấy của khách này trong chuỗi tự chia lại (1 = lần đầu). Quá maxAutoReassign thì ESCALATED.
    attempt      INTEGER     NOT NULL DEFAULT 1,
    created_at   TIMESTAMP   NOT NULL DEFAULT now(),
    expires_at   TIMESTAMP,
    decided_at   TIMESTAMP,
    decided_by   INTEGER     REFERENCES users(id),
    CONSTRAINT ck_crm_lead_assignments_via CHECK (via IN ('ROUTING', 'MANAGER', 'TRANSFER', 'CLAIM', 'IMPORT')),
    CONSTRAINT ck_crm_lead_assignments_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'CANCELLED'))
);
-- Mỗi khách chỉ có 1 dòng PENDING: hai lần gán cùng lúc thì lần sau vi phạm ràng buộc thay vì tạo hai chủ.
CREATE UNIQUE INDEX uq_crm_lead_assignments_pending ON crm_lead_assignments (contact_id) WHERE status = 'PENDING';
CREATE INDEX idx_crm_lead_assignments_contact ON crm_lead_assignments (contact_id, created_at DESC);
CREATE INDEX idx_crm_lead_assignments_user_status ON crm_lead_assignments (to_user_id, status);
-- Job quét hạn nhận mỗi 2 phút: chỉ cần các dòng PENDING.
CREATE INDEX idx_crm_lead_assignments_expiry ON crm_lead_assignments (expires_at) WHERE status = 'PENDING';

-- PENDING / ACCEPTED / ESCALATED. NULL = chưa có người phụ trách. Cột lọc nhanh, nguồn sự thật là crm_lead_assignments.
ALTER TABLE crm_contacts ADD COLUMN assignment_status VARCHAR(12);
-- Hạn nhận của lần gán PENDING hiện tại (null khi không chờ nhận): danh sách và hồ sơ hiện đồng hồ mà không cần join.
ALTER TABLE crm_contacts ADD COLUMN accept_expires_at TIMESTAMP;
-- Khách đã có người phụ trách trước Phase L coi như đã nhận, không ai phải bấm Nhận lại.
UPDATE crm_contacts SET assignment_status = 'ACCEPTED' WHERE owner_user_id IS NOT NULL AND assignment_status IS NULL;
ALTER TABLE crm_contacts ADD CONSTRAINT ck_crm_contacts_assignment_status
    CHECK (assignment_status IS NULL OR assignment_status IN ('PENDING', 'ACCEPTED', 'ESCALATED'));
CREATE INDEX idx_crm_contacts_assignment_status ON crm_contacts (assignment_status, country)
    WHERE assignment_status IN ('PENDING', 'ESCALATED');

-- Thông báo trong app (chuông). payload là JSON dạng chữ, KHÔNG chứa email/SĐT/tên khách: chỉ id và nhãn không nhạy cảm.
CREATE TABLE crm_notifications (
    id         BIGSERIAL PRIMARY KEY,
    user_id    INTEGER      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type       VARCHAR(30)  NOT NULL,
    contact_id INTEGER      REFERENCES crm_contacts(id) ON DELETE CASCADE,
    payload    TEXT,
    created_at TIMESTAMP    NOT NULL DEFAULT now(),
    read_at    TIMESTAMP,
    emailed_at TIMESTAMP,
    -- Cùng một sự kiện (job chạy lại, listener chạy lại) không tạo hai thông báo.
    dedupe_key VARCHAR(120) NOT NULL,
    CONSTRAINT uq_crm_notifications_dedupe UNIQUE (dedupe_key)
);
CREATE INDEX idx_crm_notifications_user_unread ON crm_notifications (user_id, created_at DESC) WHERE read_at IS NULL;
CREATE INDEX idx_crm_notifications_user_time ON crm_notifications (user_id, created_at DESC);

-- Cài đặt riêng của người dùng CRM. languages: mã ngôn ngữ cách nhau dấu phẩy (vi,en) để ghép lead với người nói được
-- ngôn ngữ của khách. away_*: trong khoảng này người đó không được chia lead mới.
CREATE TABLE crm_user_settings (
    user_id            INTEGER PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    display_name       VARCHAR(120),
    signature          TEXT,
    zone               VARCHAR(40),
    locale             VARCHAR(10),
    languages          VARCHAR(100),
    away_from          TIMESTAMP,
    away_until         TIMESTAMP,
    notification_prefs TEXT,
    updated_at         TIMESTAMP NOT NULL DEFAULT now()
);
