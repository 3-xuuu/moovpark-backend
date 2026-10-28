-- V104_6 — CRM email nội bộ của Moov (MKT + sales bán cho trung tâm).
--
-- Khác hẳn phễu tuyển sinh `leads` (phụ huynh của MỘT tenant, scope partner_id): bảng crm_*
-- không có tenant, chỉ người dùng nội bộ SYSTEM_ADMIN / SYSTEM_SALES / SYSTEM_MARKETING đọc.
-- Gửi và nhận thư qua Resend; bảng ở đây chỉ giữ khách, thư, sự kiện webhook và việc của sales.
-- (Số V104_6, không phải V117: main đánh số thập phân (V83_x, V104_x) để migration của main luôn xếp TRƯỚC
-- các V105+ đang chờ ở nhánh audit/sprint1-p0. Dùng số lớn hơn thì khi audit vào main, Flyway thấy V105..V116
-- thấp hơn bản đã chạy trên prod và từ chối khởi động.)
-- Tạo đủ bảng cho cả 3 đợt (kể cả crm_campaigns) để đợt sau không phải migrate lại cột.

-- 1) Vai trò mới SYSTEM_MARKETING. Danh sách phải khớp tuyệt đối enum UserRole (16 giá trị), xem V42.
ALTER TABLE user_roles DROP CONSTRAINT IF EXISTS user_roles_roles_check;
ALTER TABLE user_roles DROP CONSTRAINT IF EXISTS ck_user_roles_roles;
ALTER TABLE user_roles ADD CONSTRAINT ck_user_roles_roles CHECK (roles IN (
    'SYSTEM_ADMIN', 'SYSTEM_ACCOUNTANT', 'SYSTEM_SALES', 'SYSTEM_MARKETING',
    'CENTER', 'COMPLEX', 'PARTNER',
    'RECEPTION', 'ACADEMIC', 'SALES', 'ACCOUNTANT', 'HR', 'GATE_SCANNER', 'CASHIER',
    'TEACHER', 'PARENT'));

-- 2) Khách hàng. email mã hoá (EncryptedStringConverter), tra cứu/chống trùng qua email_hash.
CREATE TABLE crm_contacts (
    id                SERIAL PRIMARY KEY,
    center_name       VARCHAR(255),
    contact_name      VARCHAR(255),
    email             TEXT NOT NULL,
    email_hash        VARCHAR(64) NOT NULL,
    phone             TEXT,
    province          VARCHAR(120),
    country           VARCHAR(10),
    source            VARCHAR(30) NOT NULL CHECK (source IN ('PARTNER', 'EMPLOYER_INQUIRY', 'WEB_CONTACT', 'IMPORT', 'MANUAL')),
    source_ref_id     INTEGER,
    partner_id        INTEGER REFERENCES partners(id),
    consent_note      VARCHAR(500),
    owner_user_id     INTEGER REFERENCES users(id),
    stage             VARCHAR(20) NOT NULL DEFAULT 'NEW' CHECK (stage IN ('NEW', 'CONTACTED', 'DEMO', 'PROPOSAL', 'WON', 'LOST')),
    lost_reason       VARCHAR(500),
    expected_value    NUMERIC(14, 2) NOT NULL DEFAULT 0,
    score             INTEGER NOT NULL DEFAULT 0,
    next_follow_up_at TIMESTAMP,
    last_activity_at  TIMESTAMP,
    unsubscribed_at   TIMESTAMP,
    bounced_at        TIMESTAMP,
    complained_at     TIMESTAMP,
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_crm_contacts_email_hash UNIQUE (email_hash)
);
CREATE INDEX idx_crm_contacts_stage ON crm_contacts (stage);
CREATE INDEX idx_crm_contacts_owner ON crm_contacts (owner_user_id);
CREATE INDEX idx_crm_contacts_follow_up ON crm_contacts (next_follow_up_at) WHERE next_follow_up_at IS NOT NULL;
CREATE INDEX idx_crm_contacts_source_ref ON crm_contacts (source, source_ref_id);

CREATE TABLE crm_contact_tags (
    contact_id INTEGER NOT NULL REFERENCES crm_contacts(id) ON DELETE CASCADE,
    tag        VARCHAR(60) NOT NULL,
    PRIMARY KEY (contact_id, tag)
);
CREATE INDEX idx_crm_contact_tags_tag ON crm_contact_tags (tag);

-- Bộ lọc lưu lại theo từng người dùng. filters = JSON của CrmContactFilter.
CREATE TABLE crm_saved_views (
    id         SERIAL PRIMARY KEY,
    user_id    INTEGER NOT NULL REFERENCES users(id),
    name       VARCHAR(120) NOT NULL,
    filters    TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_crm_saved_views_user ON crm_saved_views (user_id);

-- 3) Template: body là markdown, biến {{center_name}} {{contact_name}}.
CREATE TABLE crm_templates (
    id                 SERIAL PRIMARY KEY,
    name               VARCHAR(120) NOT NULL,
    kind               VARCHAR(20) NOT NULL CHECK (kind IN ('ONE_TO_ONE', 'CAMPAIGN')),
    subject            VARCHAR(255) NOT NULL,
    body_markdown      TEXT NOT NULL,
    created_by_user_id INTEGER NOT NULL REFERENCES users(id),
    archived_at        TIMESTAMP,
    created_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 4) Chiến dịch gửi hàng loạt (đợt 2). filters = snapshot JSON bộ lọc lúc tạo.
CREATE TABLE crm_campaigns (
    id                 SERIAL PRIMARY KEY,
    name               VARCHAR(160) NOT NULL,
    template_id        INTEGER NOT NULL REFERENCES crm_templates(id),
    filters            TEXT NOT NULL,
    status             VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'QUEUED', 'SENDING', 'DONE', 'CANCELLED')),
    created_by_user_id INTEGER NOT NULL REFERENCES users(id),
    queued_at          TIMESTAMP,
    created_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 5) Thư gửi đi (OUT) và nhận về (IN). Hàng QUEUED chính là outbox: CrmOutboxJob gửi rồi đổi trạng thái.
CREATE TABLE crm_messages (
    id               SERIAL PRIMARY KEY,
    contact_id       INTEGER NOT NULL REFERENCES crm_contacts(id),
    campaign_id      INTEGER REFERENCES crm_campaigns(id),
    template_id      INTEGER REFERENCES crm_templates(id),
    direction        VARCHAR(5) NOT NULL CHECK (direction IN ('OUT', 'IN')),
    status           VARCHAR(20) NOT NULL CHECK (status IN ('QUEUED', 'SENT', 'DELIVERED', 'BOUNCED', 'COMPLAINED', 'FAILED', 'RECEIVED')),
    from_address     VARCHAR(255) NOT NULL,
    subject          VARCHAR(255) NOT NULL,
    html             TEXT,
    text_body        TEXT,
    provider_id      VARCHAR(100),
    message_id       VARCHAR(500),
    in_reply_to      VARCHAR(500),
    reply_token      VARCHAR(40),
    sent_by_user_id  INTEGER REFERENCES users(id),
    attempts         INTEGER NOT NULL DEFAULT 0,
    next_attempt_at  TIMESTAMP,
    last_error       VARCHAR(500),
    opened_at        TIMESTAMP,
    clicked_at       TIMESTAMP,
    sent_at          TIMESTAMP,
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_crm_messages_provider_id UNIQUE (provider_id),
    CONSTRAINT uq_crm_messages_reply_token UNIQUE (reply_token),
    -- Một khách chỉ nhận một thư mỗi chiến dịch, kể cả khi bấm "gửi" hai lần.
    CONSTRAINT uq_crm_messages_campaign_contact UNIQUE (campaign_id, contact_id)
);
CREATE INDEX idx_crm_messages_contact ON crm_messages (contact_id, created_at DESC);
CREATE INDEX idx_crm_messages_outbox ON crm_messages (next_attempt_at) WHERE status = 'QUEUED';

-- 6) Sự kiện webhook Resend. svix_id UNIQUE: Resend gửi lại cùng svix-id khi retry.
CREATE TABLE crm_events (
    id          SERIAL PRIMARY KEY,
    svix_id     VARCHAR(100) NOT NULL,
    type        VARCHAR(60) NOT NULL,
    message_id  INTEGER REFERENCES crm_messages(id),
    contact_id  INTEGER REFERENCES crm_contacts(id),
    payload     TEXT NOT NULL,
    occurred_at TIMESTAMP NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_crm_events_svix_id UNIQUE (svix_id)
);
CREATE INDEX idx_crm_events_contact ON crm_events (contact_id, occurred_at DESC);

-- 7) Việc của sales: ghi chú (kể cả cuộc gọi, Zalo ghi tay), việc cần làm, lịch sử đổi giai đoạn.
CREATE TABLE crm_notes (
    id             SERIAL PRIMARY KEY,
    contact_id     INTEGER NOT NULL REFERENCES crm_contacts(id),
    type           VARCHAR(20) NOT NULL CHECK (type IN ('NOTE', 'CALL', 'ZALO', 'MEETING')),
    content        TEXT NOT NULL,
    author_user_id INTEGER NOT NULL REFERENCES users(id),
    occurred_at    TIMESTAMP NOT NULL,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_crm_notes_contact ON crm_notes (contact_id, occurred_at DESC);

CREATE TABLE crm_tasks (
    id                  SERIAL PRIMARY KEY,
    contact_id          INTEGER NOT NULL REFERENCES crm_contacts(id),
    title               VARCHAR(255) NOT NULL,
    due_at              TIMESTAMP NOT NULL,
    assignee_user_id    INTEGER NOT NULL REFERENCES users(id),
    created_by_user_id  INTEGER NOT NULL REFERENCES users(id),
    done_at             TIMESTAMP,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_crm_tasks_open ON crm_tasks (assignee_user_id, due_at) WHERE done_at IS NULL;
CREATE INDEX idx_crm_tasks_contact ON crm_tasks (contact_id);

CREATE TABLE crm_stage_events (
    id            SERIAL PRIMARY KEY,
    contact_id    INTEGER NOT NULL REFERENCES crm_contacts(id),
    from_stage    VARCHAR(20),
    to_stage      VARCHAR(20) NOT NULL,
    actor_user_id INTEGER REFERENCES users(id),
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_crm_stage_events_contact ON crm_stage_events (contact_id, created_at DESC);
