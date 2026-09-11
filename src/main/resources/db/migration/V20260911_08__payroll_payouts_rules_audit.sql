-- Payroll đợt 3: chi trả từng người, khấu trừ theo quy tắc, lương theo buổi, audit.

-- (1) Lương theo buổi cho giáo viên: base_amount = ĐƠN GIÁ/buổi khi pay_type = PER_SESSION,
--     số buổi đếm từ class_schedules (status <> CANCELLED) trong tháng lúc sinh kỳ.
ALTER TABLE staff_compensations
    ADD COLUMN IF NOT EXISTS pay_type VARCHAR(20) NOT NULL DEFAULT 'MONTHLY';

-- (2) Chi trả theo từng người. Kỳ APPROVED: kế toán ghi nhận đã chuyển cho ai; owner
--     bấm "đã chi" cả kỳ = ghi nốt những người còn lại.
CREATE TABLE IF NOT EXISTS payroll_payouts (
    id           SERIAL PRIMARY KEY,
    period_id    INTEGER       NOT NULL REFERENCES payroll_periods (id) ON DELETE CASCADE,
    partner_id   INTEGER       NOT NULL,
    subject_type VARCHAR(10)   NOT NULL,
    staff_id     INTEGER       NOT NULL,
    amount       NUMERIC(14,2) NOT NULL,
    currency     VARCHAR(10)   NOT NULL,
    note         VARCHAR(500),
    paid_at      TIMESTAMP     NOT NULL,
    paid_by      INTEGER,
    created_at   TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_payroll_payout
    ON payroll_payouts (period_id, subject_type, staff_id);

-- (3) Quy tắc khấu trừ theo % lương cứng (BHXH/CPF/EPF...). Tenant tự đặt số —
--     KHÔNG hardcode luật; hệ chỉ gợi ý mẫu theo country ở tầng service.
CREATE TABLE IF NOT EXISTS payroll_deduction_rules (
    id          SERIAL PRIMARY KEY,
    partner_id  INTEGER       NOT NULL,
    label       VARCHAR(200)  NOT NULL,
    percent     NUMERIC(5,2)  NOT NULL,
    -- Trần số tiền trừ mỗi kỳ (NULL = không trần).
    cap_amount  NUMERIC(14,2),
    -- STAFF | TEACHER | ALL
    applies_to  VARCHAR(10)   NOT NULL DEFAULT 'ALL',
    is_active   BOOLEAN       NOT NULL DEFAULT true,
    created_by  INTEGER,
    created_at  TIMESTAMP,
    updated_at  TIMESTAMP
);
CREATE INDEX IF NOT EXISTS ix_payroll_deduction_rule_partner ON payroll_deduction_rules (partner_id);

ALTER TABLE payroll_items ADD COLUMN IF NOT EXISTS rule_id INTEGER;
CREATE UNIQUE INDEX IF NOT EXISTS ux_payroll_item_rule
    ON payroll_items (period_id, subject_type, staff_id, rule_id)
    WHERE rule_id IS NOT NULL;

-- (4) Audit: ai làm gì với kỳ/dòng nào. detail = mô tả ngắn, không join.
CREATE TABLE IF NOT EXISTS payroll_audit (
    id         SERIAL PRIMARY KEY,
    partner_id INTEGER     NOT NULL,
    period_id  INTEGER,
    item_id    INTEGER,
    action     VARCHAR(40) NOT NULL,
    detail     TEXT,
    user_id    INTEGER,
    created_at TIMESTAMP
);
CREATE INDEX IF NOT EXISTS ix_payroll_audit_period ON payroll_audit (period_id, id DESC);
CREATE INDEX IF NOT EXISTS ix_payroll_audit_partner ON payroll_audit (partner_id, id DESC);
