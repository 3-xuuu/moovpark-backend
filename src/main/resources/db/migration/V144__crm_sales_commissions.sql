-- Hoa hồng sales theo tiền đã thu (06/11).
-- Luồng: deal WON tạo một dòng hoa hồng "dự kiến" theo bảng % do admin đặt. Kế toán đối chiếu tiền đã thu (hoá đơn PAID
-- của trung tâm hoặc nhập tay), chỉnh % từng deal kèm lý do, duyệt rồi đánh dấu đã chi. Sales chỉ xem dòng của mình.

-- Loại deal: khách mới hay gia hạn, để % khác nhau. Deal cũ mặc định NEW; admin rà lại trước khi bật hoa hồng.
ALTER TABLE crm_deals
    ADD COLUMN deal_kind VARCHAR(10) NOT NULL DEFAULT 'NEW',
    -- Giá trị lúc chốt, ghi một lần khi deal sang WON. Báo cáo "doanh thu chốt" đọc cột này thay cho value (value vẫn
    -- sửa được sau khi đóng, nên tổng theo value có thể đổi sau khi kỳ đã báo cáo).
    ADD COLUMN won_value NUMERIC(14, 2),
    ADD CONSTRAINT ck_crm_deals_kind CHECK (deal_kind IN ('NEW', 'RENEWAL'));

UPDATE crm_deals SET won_value = value WHERE stage = 'WON';

-- Bảng % hoa hồng. country NULL = mọi nước, user_id NULL = mọi sales. Thứ tự ưu tiên khi tra: (sales, nước) → (sales)
-- → (nước) → (toàn cầu); trong cùng mức lấy dòng có effective_from gần nhất nhưng không sau ngày chốt deal.
-- Không sửa dòng cũ: đổi % là thêm dòng hiệu lực từ ngày mới, nên deal đã chốt vẫn tính lại ra đúng % cũ.
CREATE TABLE crm_commission_policies (
    id             SERIAL PRIMARY KEY,
    country        VARCHAR(10),
    user_id        INTEGER REFERENCES users(id) ON DELETE CASCADE,
    deal_kind      VARCHAR(10)   NOT NULL,
    percent        NUMERIC(5, 2) NOT NULL,
    effective_from DATE          NOT NULL,
    created_by     INTEGER REFERENCES users(id) ON DELETE SET NULL,
    created_at     TIMESTAMP     NOT NULL DEFAULT now(),
    CONSTRAINT ck_crm_commission_policies_kind CHECK (deal_kind IN ('NEW', 'RENEWAL')),
    CONSTRAINT ck_crm_commission_policies_pct CHECK (percent >= 0 AND percent <= 100)
);
CREATE UNIQUE INDEX uq_crm_commission_policies
    ON crm_commission_policies (COALESCE(country, ''), COALESCE(user_id, 0), deal_kind, effective_from);

-- Một dòng mỗi deal WON. ON DELETE RESTRICT: tiền đã duyệt/đã chi không được biến mất theo deal hay account.
CREATE TABLE crm_commissions (
    id                SERIAL PRIMARY KEY,
    deal_id           INTEGER        NOT NULL UNIQUE REFERENCES crm_deals(id) ON DELETE RESTRICT,
    owner_user_id     INTEGER REFERENCES users(id) ON DELETE SET NULL,
    country           VARCHAR(10)    NOT NULL,
    currency          VARCHAR(3)     NOT NULL,
    deal_kind         VARCHAR(10)    NOT NULL,
    won_value         NUMERIC(14, 2) NOT NULL,
    won_at            TIMESTAMP      NOT NULL,
    status            VARCHAR(12)    NOT NULL DEFAULT 'ESTIMATED',
    suggested_pct     NUMERIC(5, 2)  NOT NULL,
    final_pct         NUMERIC(5, 2)  NOT NULL,
    pct_reason        VARCHAR(300),
    collected_amount  NUMERIC(14, 2),
    collected_note    VARCHAR(300),
    collected_by      INTEGER REFERENCES users(id) ON DELETE SET NULL,
    collected_at      TIMESTAMP,
    -- Dự kiến (won_value x %) khi chưa thu; sau khi thu là collected_amount x final_pct.
    commission_amount NUMERIC(14, 2) NOT NULL DEFAULT 0,
    approved_by       INTEGER REFERENCES users(id) ON DELETE SET NULL,
    approved_at       TIMESTAMP,
    paid_by           INTEGER REFERENCES users(id) ON DELETE SET NULL,
    paid_at           TIMESTAMP,
    paid_ref          VARCHAR(100),
    created_at        TIMESTAMP      NOT NULL DEFAULT now(),
    updated_at        TIMESTAMP      NOT NULL DEFAULT now(),
    CONSTRAINT ck_crm_commissions_status CHECK (status IN ('ESTIMATED', 'COLLECTED', 'APPROVED', 'PAID', 'VOID')),
    CONSTRAINT ck_crm_commissions_currency CHECK (currency IN ('VND', 'USD')),
    CONSTRAINT ck_crm_commissions_pct CHECK (suggested_pct BETWEEN 0 AND 100 AND final_pct BETWEEN 0 AND 100),
    CONSTRAINT ck_crm_commissions_amounts CHECK (won_value >= 0 AND commission_amount >= 0
        AND (collected_amount IS NULL OR collected_amount >= 0))
);
CREATE INDEX idx_crm_commissions_owner ON crm_commissions (owner_user_id, won_at DESC);
CREATE INDEX idx_crm_commissions_country_status ON crm_commissions (country, status, won_at DESC);

-- Hoá đơn đã dùng làm căn cứ "đã thu". invoice_id UNIQUE: một hoá đơn chỉ tính hoa hồng cho một deal.
CREATE TABLE crm_commission_invoices (
    commission_id INTEGER        NOT NULL REFERENCES crm_commissions(id) ON DELETE CASCADE,
    invoice_id    INTEGER        NOT NULL UNIQUE REFERENCES invoice_subscriptions(id) ON DELETE RESTRICT,
    amount        NUMERIC(14, 2) NOT NULL,
    PRIMARY KEY (commission_id, invoice_id)
);
