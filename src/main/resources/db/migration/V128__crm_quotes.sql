-- Phase D: bảng giá, báo giá và duyệt chiết khấu.
-- Số V128 là số tạm sau V127 trên main; đổi lại lúc merge nếu nhánh khác lấy mất.
-- Chỉ thêm bảng mới, index và constraint: không sửa cột/enum cũ, rollback an toàn.
-- Giá niêm yết KHÔNG chép sang đây: mỗi dòng báo giá giữ đơn giá đã chốt tại lúc tạo (snapshot), còn nguồn gốc vẫn là
-- plan_pricing. Nhờ vậy đổi giá gói sau này không làm đổi báo giá cũ.

-- Khung chiết khấu của từng nước/gói. country NULL = toàn cầu, plan_id NULL = mọi gói.
-- Chỉ SYSTEM_ADMIN sửa (kiểm ở service); bảng rỗng nghĩa là mọi mức chiết khấu đều phải duyệt.
CREATE TABLE crm_discount_policies (
    id              SERIAL PRIMARY KEY,
    country         VARCHAR(10),
    plan_id         INTEGER REFERENCES subscription_plans(id) ON DELETE CASCADE,
    rep_max_pct     NUMERIC(5, 2) NOT NULL DEFAULT 0,
    manager_max_pct NUMERIC(5, 2) NOT NULL DEFAULT 0,
    created_at      TIMESTAMP     NOT NULL DEFAULT now(),
    updated_at      TIMESTAMP     NOT NULL DEFAULT now(),
    CONSTRAINT ck_crm_discount_policies_rep
        CHECK (rep_max_pct >= 0 AND rep_max_pct <= 100),
    CONSTRAINT ck_crm_discount_policies_manager
        CHECK (manager_max_pct >= 0 AND manager_max_pct <= 100),
    -- Khung giám đốc phải rộng hơn hoặc bằng khung rep, nếu không mức "rep tự chốt" vô nghĩa.
    CONSTRAINT ck_crm_discount_policies_order CHECK (rep_max_pct <= manager_max_pct)
);

-- Bốn tổ hợp khoá. NULL không so bằng được trong UNIQUE thường, nên tách partial index.
CREATE UNIQUE INDEX uq_crm_discount_policies_both
    ON crm_discount_policies (country, plan_id) WHERE country IS NOT NULL AND plan_id IS NOT NULL;
CREATE UNIQUE INDEX uq_crm_discount_policies_country
    ON crm_discount_policies (country) WHERE country IS NOT NULL AND plan_id IS NULL;
CREATE UNIQUE INDEX uq_crm_discount_policies_plan
    ON crm_discount_policies (plan_id) WHERE country IS NULL AND plan_id IS NOT NULL;
CREATE UNIQUE INDEX uq_crm_discount_policies_global
    ON crm_discount_policies ((1)) WHERE country IS NULL AND plan_id IS NULL;

-- Số báo giá theo nước/năm. Bảng đếm giữ số cuối cùng; cấp số trong cùng transaction tạo báo giá nên rollback không
-- tiêu số. Khác sequence cũ: bảng crm_quote_counters cho VN/2026 chạy 0001, 0002 còn SG/2026 bắt đầu lại 0001.
CREATE TABLE crm_quote_counters (
    country    VARCHAR(10) NOT NULL,
    quote_year INTEGER     NOT NULL,
    last_no    INTEGER     NOT NULL DEFAULT 0,
    PRIMARY KEY (country, quote_year)
);

CREATE TABLE crm_quotes (
    id               SERIAL PRIMARY KEY,
    deal_id          INTEGER       NOT NULL REFERENCES crm_deals(id) ON DELETE RESTRICT,
    quote_no         VARCHAR(40)   NOT NULL,
    quote_year       INTEGER       NOT NULL,
    country          VARCHAR(10)   NOT NULL,
    currency         VARCHAR(3)    NOT NULL,
    discount_pct     NUMERIC(5, 2) NOT NULL DEFAULT 0,
    subtotal         NUMERIC(18, 2) NOT NULL DEFAULT 0,
    total            NUMERIC(18, 2) NOT NULL DEFAULT 0,
    -- Sửa báo giá tăng revision; approval/PDF gắn với đúng bản số liệu đã duyệt/gửi.
    revision         INTEGER       NOT NULL DEFAULT 1,
    -- Idempotency của nút Tạo: cùng client_request_id trả lại báo giá cũ, không tiêu thêm số.
    client_request_id VARCHAR(100),
    valid_until      DATE          NOT NULL,
    -- Ảnh chụp giá gói, khung chiết khấu và các dòng tại lúc tạo/sửa. Không đọc lại plan_pricing khi hiện báo giá cũ.
    pricing_snapshot JSONB         NOT NULL DEFAULT '{}'::jsonb,
    status           VARCHAR(20)   NOT NULL DEFAULT 'DRAFT',
    created_by       INTEGER       REFERENCES users(id) ON DELETE SET NULL,
    sent_at          TIMESTAMP,
    accepted_at      TIMESTAMP,
    rejected_at      TIMESTAMP,
    expired_at       TIMESTAMP,
    created_at       TIMESTAMP     NOT NULL DEFAULT now(),
    updated_at       TIMESTAMP     NOT NULL DEFAULT now(),
    CONSTRAINT uq_crm_quotes_no UNIQUE (quote_no),
    CONSTRAINT ck_crm_quotes_currency CHECK (currency IN ('VND', 'USD')),
    CONSTRAINT ck_crm_quotes_discount CHECK (discount_pct >= 0 AND discount_pct <= 100),
    CONSTRAINT ck_crm_quotes_amounts CHECK (subtotal >= 0 AND total >= 0 AND total <= subtotal),
    CONSTRAINT ck_crm_quotes_status CHECK (status IN
        ('DRAFT', 'PENDING_L1', 'PENDING_L2', 'APPROVED', 'SENT', 'ACCEPTED', 'REJECTED', 'EXPIRED')),
    -- ACCEPTED/EXPIRED chỉ có sau khi gửi; REJECTED có thể xảy ra trước khi gửi (giám đốc từ chối).
    CONSTRAINT ck_crm_quotes_sent CHECK (status IN ('DRAFT', 'PENDING_L1', 'PENDING_L2', 'APPROVED', 'REJECTED')
        OR sent_at IS NOT NULL)
);

CREATE UNIQUE INDEX uq_crm_quotes_client_request ON crm_quotes (client_request_id)
    WHERE client_request_id IS NOT NULL;
CREATE INDEX idx_crm_quotes_deal ON crm_quotes (deal_id, created_at DESC);
CREATE INDEX idx_crm_quotes_country_status ON crm_quotes (country, status, created_at DESC);
CREATE INDEX idx_crm_quotes_creator ON crm_quotes (created_by, created_at DESC);
-- Quét báo giá đã gửi mà đã quá hạn; báo giá còn APPROVED chưa gửi thì sales tự sửa/gửi lại, không tự đánh EXPIRED.
CREATE INDEX idx_crm_quotes_expiry ON crm_quotes (valid_until, id) WHERE status = 'SENT';

CREATE TABLE crm_quote_lines (
    id            BIGSERIAL PRIMARY KEY,
    quote_id      INTEGER       NOT NULL REFERENCES crm_quotes(id) ON DELETE CASCADE,
    plan_id       INTEGER       NOT NULL REFERENCES subscription_plans(id),
    -- Sao chép mã/tên gói để báo giá cũ vẫn đọc được khi catalog đổi tên hoặc gói ngừng bán.
    plan_code     VARCHAR(50)   NOT NULL,
    plan_name     VARCHAR(100)  NOT NULL,
    billing_cycle VARCHAR(8)    NOT NULL,
    quantity      INTEGER       NOT NULL DEFAULT 1,
    unit_price    NUMERIC(18, 2) NOT NULL,
    line_total    NUMERIC(18, 2) NOT NULL,
    sort_order    INTEGER       NOT NULL DEFAULT 0,
    created_at    TIMESTAMP     NOT NULL DEFAULT now(),
    CONSTRAINT ck_crm_quote_lines_cycle CHECK (billing_cycle IN ('MONTHLY', 'YEARLY')),
    CONSTRAINT ck_crm_quote_lines_quantity CHECK (quantity > 0 AND quantity <= 100000),
    CONSTRAINT ck_crm_quote_lines_amounts CHECK (unit_price >= 0 AND line_total >= 0),
    -- Một gói chỉ xuất hiện một lần cho mỗi chu kỳ trong cùng báo giá: số lượng gộp vào dòng đó.
    CONSTRAINT uq_crm_quote_lines_plan UNIQUE (quote_id, plan_id, billing_cycle)
);
CREATE INDEX idx_crm_quote_lines_quote ON crm_quote_lines (quote_id, sort_order, id);

-- Lịch sử quyết định. Giữ cả dòng cũ sau khi sửa báo giá đã duyệt rồi duyệt lại: nhật ký không được mất.
CREATE TABLE crm_quote_approvals (
    id               BIGSERIAL PRIMARY KEY,
    quote_id         INTEGER      NOT NULL REFERENCES crm_quotes(id) ON DELETE CASCADE,
    -- Bản số liệu đã duyệt: sửa quote tăng revision, approval cũ vẫn giữ đúng số đã ký.
    quote_revision   INTEGER      NOT NULL DEFAULT 1,
    level            VARCHAR(4)   NOT NULL,
    approver_user_id INTEGER      REFERENCES users(id) ON DELETE SET NULL,
    decision         VARCHAR(10)  NOT NULL,
    reason           VARCHAR(500),
    discount_pct     NUMERIC(5, 2),
    subtotal         NUMERIC(18, 2),
    total            NUMERIC(18, 2),
    lines_snapshot   JSONB,
    decided_at       TIMESTAMP    NOT NULL DEFAULT now(),
    created_at       TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT ck_crm_quote_approvals_level CHECK (level IN ('AUTO', 'L1', 'L2')),
    CONSTRAINT ck_crm_quote_approvals_decision CHECK (decision IN ('APPROVED', 'REJECTED'))
);
CREATE INDEX idx_crm_quote_approvals_quote ON crm_quote_approvals (quote_id, quote_revision, level, decided_at DESC);
