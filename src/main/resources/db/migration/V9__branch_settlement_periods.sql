-- V9 — P3 (docs/ROLE_FUNCTION_MAP.md §9.7, §10): chốt kỳ đối soát root ↔ chi nhánh.
--
-- Trước V9 trang Đối soát chỉ là BẢNG TÍNH: mở ra là tính lại từ revenue_ledger. Đủ để
-- xem, không đủ để làm việc — không ai biết kỳ nào đã chốt, đã chuyển tiền chưa, chuyển
-- theo số nào. Bảng này mô phỏng đúng vòng đời kỳ royalty MoovPark ↔ root đang có
-- (royalty_periods): chốt thì đóng băng số, chuyển tiền thì lưu chứng từ.
--
-- BA trạng thái, nhưng chỉ HAI có dòng trong bảng:
--   OPEN    — chưa có dòng. Số tính trực tiếp từ sổ, còn thay đổi khi phát sinh giao dịch.
--   CLOSED  — đã chốt: số đóng băng trong các cột *_snapshot, chờ chuyển tiền.
--   SETTLED — đã chuyển tiền, có settled_at (+ proof_url nếu có chứng từ).
--
-- WHY không tạo dòng DRAFT lúc mở trang (khác royalty_periods): xem một báo cáo không
-- được GHI dữ liệu. Kỳ royalty do admin MoovPark chủ động mở nên tạo DRAFT là hành vi có
-- chủ ý; ở đây bất kỳ ai xem được Đối soát (gồm kế toán chi nhánh) cũng sẽ vô tình tạo kỳ.
--
-- Số tiền dùng numeric(18,2) khớp revenue_ledger (royalty_periods dùng bigint vì kỳ đó
-- chốt theo đồng nguyên, còn đây phải khớp từng đồng với sổ để đối chiếu).
-- Không FK: cùng quy ước với revenue_ledger/royalty_periods (bảng sổ, không ràng buộc chéo).

CREATE TABLE IF NOT EXISTS branch_settlement_periods (
    id                  bigserial PRIMARY KEY,
    root_id             integer        NOT NULL,
    branch_id           integer        NOT NULL,
    period              varchar(7)     NOT NULL,
    seller_gross        numeric(18,2)  DEFAULT 0 NOT NULL,
    commission          numeric(18,2)  DEFAULT 0 NOT NULL,
    held_by_root        numeric(18,2)  DEFAULT 0 NOT NULL,
    net_transfer        numeric(18,2)  DEFAULT 0 NOT NULL,
    direction           varchar(20)    NOT NULL,
    currency            varchar(10)    DEFAULT 'VND' NOT NULL,
    status              varchar(20)    DEFAULT 'CLOSED' NOT NULL,
    closed_by_user_id   integer,
    closed_at           timestamp without time zone,
    settled_at          timestamp without time zone,
    proof_url           varchar(500),
    note                varchar(500),
    created_at          timestamp without time zone DEFAULT now() NOT NULL
);

COMMENT ON TABLE branch_settlement_periods IS
    'Kỳ đối soát nội bộ root ↔ chi nhánh đã chốt. Không có dòng = kỳ còn mở (số tính trực tiếp từ revenue_ledger).';
COMMENT ON COLUMN branch_settlement_periods.net_transfer IS
    'held_by_root − commission tại thời điểm chốt. Dương = root trả chi nhánh.';

-- Một chi nhánh chỉ có MỘT kỳ cho mỗi tháng: chốt hai lần là hai con số cùng tồn tại,
-- không ai biết dựa vào đâu để chuyển tiền.
CREATE UNIQUE INDEX IF NOT EXISTS ux_branch_settlement_branch_period
    ON branch_settlement_periods (branch_id, period);

-- Truy vấn chính: root mở trang Đối soát một kỳ → lấy mọi dòng đã chốt của cây mình.
CREATE INDEX IF NOT EXISTS ix_branch_settlement_root_period
    ON branch_settlement_periods (root_id, period);

ALTER TABLE branch_settlement_periods
    DROP CONSTRAINT IF EXISTS branch_settlement_periods_status_check;
ALTER TABLE branch_settlement_periods
    ADD CONSTRAINT branch_settlement_periods_status_check
        CHECK (status IN ('CLOSED', 'SETTLED'));

ALTER TABLE branch_settlement_periods
    DROP CONSTRAINT IF EXISTS branch_settlement_periods_direction_check;
ALTER TABLE branch_settlement_periods
    ADD CONSTRAINT branch_settlement_periods_direction_check
        CHECK (direction IN ('ROOT_PAYS_BRANCH', 'BRANCH_PAYS_ROOT', 'SETTLED'));
