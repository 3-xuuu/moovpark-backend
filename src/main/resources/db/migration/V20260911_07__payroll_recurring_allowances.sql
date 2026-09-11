-- Payroll: phụ cấp/khấu trừ CỐ ĐỊNH gắn hợp đồng lương.
--
-- WHY: xăng xe / ăn trưa / tạm ứng cố định lặp lại mỗi tháng. Nhập tay từng dòng
-- cho từng người mỗi kỳ là lý do người dùng bỏ module. Gắn vào hợp đồng để
-- generatePeriod tự sinh; đổi mức = ký hợp đồng mới (giữ lịch sử như lương cứng).
CREATE TABLE IF NOT EXISTS compensation_allowances (
    id              SERIAL PRIMARY KEY,
    compensation_id INTEGER       NOT NULL REFERENCES staff_compensations (id) ON DELETE CASCADE,
    -- ALLOWANCE | DEDUCTION (PayrollItemType). Không cho BASE/COMMISSION/BONUS/ADJUSTMENT.
    item_type       VARCHAR(20)   NOT NULL,
    label           VARCHAR(200)  NOT NULL,
    amount          NUMERIC(14,2) NOT NULL,
    created_at      TIMESTAMP
);
CREATE INDEX IF NOT EXISTS ix_comp_allowance_comp ON compensation_allowances (compensation_id);

-- Dòng lương sinh từ phụ cấp cố định trỏ về nguồn để (1) idempotent theo kỳ và
-- (2) đồng bộ lại khi hợp đồng đổi. KHÔNG dùng cặp source_type/source_ref_id:
-- ux_payroll_item_source là unique TOÀN CỤC (1 nguồn = 1 dòng duy nhất mọi kỳ,
-- đúng cho hoa hồng tái tục) — phụ cấp cố định thì mỗi kỳ 1 dòng.
ALTER TABLE payroll_items ADD COLUMN IF NOT EXISTS allowance_id INTEGER;
CREATE UNIQUE INDEX IF NOT EXISTS ux_payroll_item_allowance
    ON payroll_items (period_id, allowance_id)
    WHERE allowance_id IS NOT NULL;
