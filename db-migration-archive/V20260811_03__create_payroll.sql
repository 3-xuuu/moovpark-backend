-- =============================================================================
-- Payroll P1 — lương cứng + bảng lương tháng + phiếu lương
-- Target DB: PostgreSQL
--
-- VẤN ĐỀ: hệ đã quản nhân sự (staffs), chỉ tiêu (kpi_targets) và doanh thu
-- (revenue_ledger) nhưng không có chỗ nào trả lời "tháng này trả ai bao nhiêu".
-- Trung tâm đang làm việc đó trên Excel ngoài hệ thống.
--
-- NGUYÊN TẮC THIẾT KẾ: bảng lương là SỔ CÁI, không phải bảng tính.
--   * Mỗi khoản là một DÒNG có snapshot căn cứ tính tại thời điểm phát sinh.
--   * Sửa số của kỳ đã khoá = ghi dòng đối ứng ở kỳ sau, KHÔNG UPDATE dòng cũ.
--   * Bảng lương tháng 3 phải giữ nguyên số kể cả khi tháng 6 tăng lương hoặc
--     đổi % hoa hồng — nên mọi căn cứ đều được sao chép vào dòng, không join lại.
--
-- WHY KHÔNG dùng CHECK constraint cho các cột enum: theo quy ước đã chọn từ
--   V20260806_01 — ddl-auto=update không tự sửa CHECK cũ, mỗi lần thêm giá trị
--   enum lại phải nhớ viết migration DROP/ADD. Ràng buộc tập giá trị đặt ở tầng
--   Java enum (@Enumerated(STRING)).
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1. staff_compensations — hợp đồng lương có phiên bản
--
-- WHY versioned (effective_from/effective_to) thay vì 1 cột salary trên staffs?
--   Tăng lương giữa năm là chuyện thường. Nếu ghi đè, bảng lương các tháng
--   trước hoặc phải chấp nhận sai, hoặc phải tự lưu lại số cũ ở nơi khác. Ở đây
--   tăng lương = INSERT một dòng mới và đóng dòng cũ; tra lương tại bất kỳ mốc
--   thời gian nào cũng ra đúng số đã ký.
--
-- WHY neo vào staff_id chứ KHÔNG phải user_id?
--   staffs.user_id NULL với nhân sự không tài khoản (bảo mẫu, tạp vụ, thủ kho —
--   xem V20260804_03). Họ vẫn nhận lương. Neo user_id sẽ bỏ rơi đúng nhóm này.
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS staff_compensations (
    id             SERIAL PRIMARY KEY,
    -- Node của tenant sở hữu bản ghi (root hoặc chi nhánh) — dùng để scope query.
    partner_id     INTEGER       NOT NULL,
    staff_id       INTEGER       NOT NULL,
    -- Mốc bắt đầu hiệu lực. Kỳ lương tháng T lấy hợp đồng có hiệu lực tại ngày
    -- cuối tháng T (xem PayrollServiceImpl.resolveCompensation).
    effective_from DATE          NOT NULL,
    -- NULL = đang áp dụng. Đóng lại khi có hợp đồng mới thay thế.
    effective_to   DATE,
    -- Lương cứng THÁNG. P1 cố tình chỉ hỗ trợ lương tháng cố định: lương theo
    -- giờ/theo buổi cần chấm công nhân viên — thứ hệ chưa có (chỉ có điểm danh
    -- HỌC SINH). Thêm cột pay_type khi nào có bảng công thật, không sớm hơn.
    base_amount    NUMERIC(14,2) NOT NULL,
    currency       VARCHAR(10)   NOT NULL,
    note           VARCHAR(500),
    -- users.id của người lập — lương là dữ liệu nhạy cảm, phải truy được ai đặt.
    created_by     INTEGER,
    created_at     TIMESTAMP,
    updated_at     TIMESTAMP
);

CREATE INDEX IF NOT EXISTS ix_staff_comp_staff
    ON staff_compensations (staff_id, effective_from DESC);

CREATE INDEX IF NOT EXISTS ix_staff_comp_partner
    ON staff_compensations (partner_id);

-- Mỗi nhân sự chỉ có MỘT hợp đồng đang mở. Partial index vì Postgres coi NULL
-- là distinct trong UNIQUE thường → UNIQUE(staff_id, effective_to) sẽ không
-- chặn được đúng cái cần chặn (nhiều dòng cùng effective_to = NULL).
CREATE UNIQUE INDEX IF NOT EXISTS ux_staff_comp_open
    ON staff_compensations (staff_id)
    WHERE effective_to IS NULL;

-- ---------------------------------------------------------------------------
-- 2. payroll_periods — kỳ lương tháng, có trạng thái chốt
--
-- WHY kỳ lương chỉ tạo ở ROOT (partner_id = root của cây tenant)?
--   Staff của cả cây (root + chi nhánh) đều nằm trong tầm nhìn của root. Nếu
--   cho phép cả root lẫn chi nhánh tạo kỳ cho cùng một tháng, một nhân sự chi
--   nhánh sẽ xuất hiện trong hai bảng lương và bị trả lương hai lần — sai lầm
--   này chỉ lộ ra ở khâu chi tiền. UNIQUE (partner_id, period) một mình không
--   chặn được vì hai partner_id khác nhau; ràng buộc "chỉ root" enforce ở
--   service (PayrollServiceImpl.requirePayrollManager).
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS payroll_periods (
    id              SERIAL PRIMARY KEY,
    partner_id      INTEGER       NOT NULL,
    -- Mốc tháng, luôn lưu ngày mùng 1 (yyyy-mm-01) — mirror kpi_targets.period.
    period          DATE          NOT NULL,
    -- PayrollPeriodStatus: DRAFT | LOCKED | APPROVED | PAID.
    status          VARCHAR(20)   NOT NULL DEFAULT 'DRAFT',
    currency        VARCHAR(10)   NOT NULL,
    -- Tổng chốt lại tại thời điểm khoá kỳ. Là SNAPSHOT, không phải cache:
    -- sau khi khoá, dòng chi tiết không đổi nữa nên hai con số không thể lệch.
    total_gross     NUMERIC(14,2) NOT NULL DEFAULT 0,
    total_deduction NUMERIC(14,2) NOT NULL DEFAULT 0,
    total_net       NUMERIC(14,2) NOT NULL DEFAULT 0,
    staff_count     INTEGER       NOT NULL DEFAULT 0,
    note            VARCHAR(500),
    locked_at       TIMESTAMP,
    locked_by       INTEGER,
    approved_at     TIMESTAMP,
    approved_by     INTEGER,
    paid_at         TIMESTAMP,
    paid_by         INTEGER,
    created_at      TIMESTAMP,
    updated_at      TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_payroll_period
    ON payroll_periods (partner_id, period);

-- ---------------------------------------------------------------------------
-- 3. payroll_items — từng khoản của từng người trong một kỳ
--
-- WHY amount cho phép ÂM thay vì tách cột thu/chi?
--   Mirror revenue_ledger.gross_amount: khoản trừ (DEDUCTION) và khoản đối ứng
--   (ADJUSTMENT khi phải sửa số của kỳ đã khoá) là cùng một loại dữ liệu, chỉ
--   khác dấu. Tách cột sẽ khiến mọi phép cộng phải nhớ trừ đúng cột — chỗ dễ
--   quên nhất trong bảng lương.
--
-- WHY có sẵn source_type/source_ref_id/rule_percent/base_amount khi P1 chưa
-- tính hoa hồng tự động?
--   P2 sẽ sinh dòng COMMISSION từ event (revenue_ledger, lead WON). Thiếu khoá
--   nguồn thì một event bị replay sẽ trả hoa hồng hai lần, và không có snapshot
--   thì hoa hồng đã trả sẽ đổi số khi rule đổi %. Cả hai đều là lỗi tiền bạc,
--   nên cột phải có từ đầu — thêm sau đồng nghĩa với backfill dữ liệu tiền.
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS payroll_items (
    id           SERIAL PRIMARY KEY,
    period_id    INTEGER       NOT NULL
                 REFERENCES payroll_periods (id) ON DELETE CASCADE,
    -- Nhân đôi từ period để query "lương của tenant X qua các tháng" không cần
    -- join, và để scope quyền đọc ở tầng repository.
    partner_id   INTEGER       NOT NULL,
    staff_id     INTEGER       NOT NULL,
    -- PayrollItemType: BASE | ALLOWANCE | COMMISSION | BONUS | DEDUCTION | ADJUSTMENT.
    item_type    VARCHAR(20)   NOT NULL,
    -- Nhãn hiện trên phiếu lương ("Phụ cấp xăng xe", "Thưởng chốt 12 hợp đồng").
    label        VARCHAR(200),
    amount       NUMERIC(14,2) NOT NULL,
    currency     VARCHAR(10)   NOT NULL,
    -- Nguồn phát sinh tự động (P2): 'REVENUE_LEDGER' | 'LEAD_WON' | ...
    -- NULL = do người dùng nhập tay.
    source_type  VARCHAR(40),
    source_ref_id BIGINT,
    -- Snapshot căn cứ tính tại thời điểm ghi (P2). Với BASE = mức lương cứng đã ký.
    rule_percent NUMERIC(5,2),
    base_amount  NUMERIC(14,2),
    note         VARCHAR(500),
    created_by   INTEGER,
    created_at   TIMESTAMP,
    updated_at   TIMESTAMP
);

CREATE INDEX IF NOT EXISTS ix_payroll_item_period_staff
    ON payroll_items (period_id, staff_id);

CREATE INDEX IF NOT EXISTS ix_payroll_item_staff
    ON payroll_items (staff_id);

-- Idempotency của dòng sinh tự động: một sự kiện nguồn chỉ đẻ ra đúng một dòng
-- mỗi loại. Partial index vì dòng nhập tay có source_ref_id NULL và được phép
-- trùng nhau tuỳ ý (hai khoản phụ cấp cùng tên là hợp lệ).
CREATE UNIQUE INDEX IF NOT EXISTS ux_payroll_item_source
    ON payroll_items (item_type, source_type, source_ref_id)
    WHERE source_ref_id IS NOT NULL;

-- Mỗi người chỉ có MỘT dòng lương cứng trong một kỳ — chặn double-pay khi
-- generate bị bấm hai lần.
CREATE UNIQUE INDEX IF NOT EXISTS ux_payroll_item_base
    ON payroll_items (period_id, staff_id)
    WHERE item_type = 'BASE';

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP TABLE IF EXISTS payroll_items;
-- DROP TABLE IF EXISTS payroll_periods;
-- DROP TABLE IF EXISTS staff_compensations;
