-- Phase B: tách Account (trung tâm) và Deal (cơ hội bán) khỏi crm_contacts. Chỉ thêm bảng mới và cột có default/nullable
-- để rollback an toàn: crm_contacts.stage / lost_reason / expected_value vẫn là bản sao của deal chính (shim), mọi màn
-- cũ đọc chúng như trước. Số V104_17 là tạm: kiểm flyway_schema_history trên prod trước khi merge.
-- Backfill account/deal KHÔNG nằm ở đây: gộp theo tên cần CrmText.fold (bỏ dấu tiếng Việt) mà SQL không có, và plan
-- yêu cầu in số liệu thử trước khi ghi. Chạy bằng POST /api/admin/crm/accounts/backfill (mặc định dry-run).

-- Trung tâm: một tổ chức có thể có nhiều người liên hệ và nhiều deal.
CREATE TABLE crm_accounts (
    id               SERIAL PRIMARY KEY,
    name             VARCHAR(255) NOT NULL,
    -- CrmText.fold(name). Khách không có tên trung tâm dùng '#c<id khách>' (không trùng khoá nào) để mỗi người là một account.
    name_key         VARCHAR(255) NOT NULL,
    country          VARCHAR(10)  NOT NULL,
    subdivision_code VARCHAR(40),
    -- Nối tenant MoovOS khi trung tâm đã dùng nền tảng: một partner chỉ thuộc một account.
    partner_id       INTEGER REFERENCES partners(id),
    owner_user_id    INTEGER REFERENCES users(id) ON DELETE SET NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at       TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_crm_accounts_partner ON crm_accounts (partner_id) WHERE partner_id IS NOT NULL;
CREATE INDEX idx_crm_accounts_country_key ON crm_accounts (country, name_key);
CREATE INDEX idx_crm_accounts_owner ON crm_accounts (owner_user_id);

-- Cơ hội bán. country là bản sao từ account để phạm vi dữ liệu lọc không phải join.
CREATE TABLE crm_deals (
    id                 SERIAL PRIMARY KEY,
    account_id         INTEGER       NOT NULL REFERENCES crm_accounts(id) ON DELETE CASCADE,
    primary_contact_id INTEGER       REFERENCES crm_contacts(id) ON DELETE SET NULL,
    owner_user_id      INTEGER       REFERENCES users(id) ON DELETE SET NULL,
    country            VARCHAR(10)   NOT NULL,
    stage              VARCHAR(20)   NOT NULL DEFAULT 'NEW',
    value              NUMERIC(14, 2) NOT NULL DEFAULT 0,
    -- Tiền tách VND / USD, không quy đổi (quyết định 12 của plan).
    currency           VARCHAR(3)    NOT NULL DEFAULT 'VND',
    expected_close_on  DATE,
    -- Mã ổn định (PRICE, COMPETITOR...), web dịch nhãn. lost_note là chữ tự do kèm theo.
    lost_reason_code   VARCHAR(40),
    lost_note          VARCHAR(500),
    stage_entered_at   TIMESTAMP     NOT NULL DEFAULT now(),
    closed_at          TIMESTAMP,
    created_at         TIMESTAMP     NOT NULL DEFAULT now(),
    updated_at         TIMESTAMP     NOT NULL DEFAULT now(),
    CONSTRAINT ck_crm_deals_stage CHECK (stage IN ('NEW', 'CONTACTED', 'DEMO', 'PROPOSAL', 'WON', 'LOST')),
    CONSTRAINT ck_crm_deals_currency CHECK (currency IN ('VND', 'USD')),
    CONSTRAINT ck_crm_deals_value CHECK (value >= 0),
    -- Đã đóng (WON/LOST) khi và chỉ khi có closed_at: báo cáo đếm deal đóng theo closed_at.
    CONSTRAINT ck_crm_deals_closed CHECK ((stage IN ('WON', 'LOST')) = (closed_at IS NOT NULL))
);
CREATE INDEX idx_crm_deals_account ON crm_deals (account_id);
CREATE INDEX idx_crm_deals_primary_contact ON crm_deals (primary_contact_id) WHERE primary_contact_id IS NOT NULL;
CREATE INDEX idx_crm_deals_stage ON crm_deals (country, stage, updated_at DESC);
CREATE INDEX idx_crm_deals_owner ON crm_deals (owner_user_id, stage);

-- Lịch sử đổi giai đoạn của deal: nguồn cho tỉ lệ chốt và thời gian ở từng giai đoạn. Chỉ thêm, không sửa.
CREATE TABLE crm_deal_stage_events (
    id            BIGSERIAL PRIMARY KEY,
    deal_id       INTEGER     NOT NULL REFERENCES crm_deals(id) ON DELETE CASCADE,
    from_stage    VARCHAR(20),
    to_stage      VARCHAR(20) NOT NULL,
    actor_user_id INTEGER     REFERENCES users(id) ON DELETE SET NULL,
    created_at    TIMESTAMP   NOT NULL DEFAULT now()
);
CREATE INDEX idx_crm_deal_stage_events_deal ON crm_deal_stage_events (deal_id, created_at DESC);

-- Khách thuộc account nào (null cho tới khi chạy backfill; khách tạo mới được gắn lúc tạo).
ALTER TABLE crm_contacts ADD COLUMN account_id INTEGER REFERENCES crm_accounts(id) ON DELETE SET NULL;
CREATE INDEX idx_crm_contacts_account ON crm_contacts (account_id) WHERE account_id IS NOT NULL;

-- Vòng đời marketing → sales. Chỉ đi lên tự động (LEAD → MQL → SQL → CUSTOMER); DISQUALIFIED do người đặt.
ALTER TABLE crm_contacts ADD COLUMN lifecycle VARCHAR(14) NOT NULL DEFAULT 'LEAD';
ALTER TABLE crm_contacts ADD CONSTRAINT ck_crm_contacts_lifecycle
    CHECK (lifecycle IN ('LEAD', 'MQL', 'SQL', 'CUSTOMER', 'DISQUALIFIED'));

-- Khách có sẵn: suy vòng đời từ dữ liệu hiện có (ngưỡng MQL 30 là mặc định của plan; chạy một lần).
UPDATE crm_contacts SET lifecycle = 'MQL' WHERE score >= 30;
UPDATE crm_contacts SET lifecycle = 'SQL'
    WHERE owner_user_id IS NOT NULL AND assignment_status = 'ACCEPTED' AND stage IN ('CONTACTED', 'DEMO', 'PROPOSAL');
UPDATE crm_contacts SET lifecycle = 'CUSTOMER' WHERE stage = 'WON' OR source = 'PARTNER';
CREATE INDEX idx_crm_contacts_lifecycle ON crm_contacts (lifecycle, country);
