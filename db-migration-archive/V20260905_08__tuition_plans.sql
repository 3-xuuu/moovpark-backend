-- ============================================================================
-- V20260905_08: tuition_plans + class_tuition_plans + tuition_charges — day
--   la Pha 1 cua docs/TUITION_PLAN.md: BANG GIA hoc phi (khai niem chua ton
--   tai o dau trong he thong — hoc thuat khong co cot tien nao, xem muc 1
--   trong doc). Pha nay CHI dung schema + entity + admin CRUD bang gia +
--   gan goi vao lop. Sinh tuition_charges that + noi vao payment-intent la
--   Pha 2 (TuitionPaymentSourceType.TUITION_CHARGE se them enum value DUNG
--   luc do — themsom la dead code khong test duoc, xem javadoc
--   TuitionPaymentSourceType hien tai).
--
-- WHY 3 bang thay vi 1 cot price o classes?
--   Gia doi theo ky/chien dich va can audit "luc ban gia bao nhieu"; lop thi
--   doi ten/doi GV/doi si so doc lap. Gop chung -> moi lan sua gia la mat
--   dau gia cu, ma invoices lai duoc sinh SAU do -> khong doi chieu nguoc
--   duoc. Day dung ly do center_key_configs tach khoi partners.pass_configs
--   tu dau — mirror pattern do, KHONG dung lai bang do (gia MoovPass
--   Entry/Day/Session la catalog toan nen tang do SYSTEM_ADMIN cau hinh;
--   hoc phi la gia rieng cua tung center, center tu quan).
--
-- WHY tuition_plans KHONG co cot name_i18n (khac ban thiet ke dau trong
-- TUITION_PLAN.md)?
--   YAGNI: ClassEntity.className hien tai CUNG khong co i18n (hien thang cho
--   phu huynh nguyen van) — TuitionCharge.planNameSnapshot/classNameSnapshot
--   theo dung do, khong can vuot chuan da co. Them duoc sau neu can.
-- ============================================================================

-- ─────────────────────────────────────────────────────────────────
-- Bang gia. Thuoc partner. Versioning kieu "close old + create new" mirror
-- center_key_configs (active = effective_to IS NULL).
-- ─────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS tuition_plans (
    id                  SERIAL PRIMARY KEY,
    partner_id          INTEGER NOT NULL REFERENCES partners(id),
    name                VARCHAR(255) NOT NULL,
    -- ONE_TIME (tron goi) | PER_SESSION (gia/buoi x so buoi). Xem
    -- TuitionChargeType — CHUA co MONTHLY (hoc phi theo thang) o v1, keo
    -- theo ca co may cron sinh charge dinh ky — hoan co chu dich.
    charge_type         VARCHAR(20) NOT NULL,
    -- So buoi ap dung gia PER_SESSION. NULL -> luc tinh charge lay
    -- classes.number_of_sessions (dung nguon cap MoovPass bundled hien tai).
    sessions            INTEGER,
    price               NUMERIC(18,2),
    price_per_session   NUMERIC(18,2),
    currency_code       VARCHAR(3) NOT NULL,
    -- Han dong = ngay phat sinh charge + due_days. NULL -> khong ap han.
    due_days            INTEGER,
    effective_from      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    effective_to        TIMESTAMP,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP,
    created_by          INTEGER
);

-- Truy van "danh sach goi dang ban cua 1 center" la truy van nong nhat (moi
-- lan mo man gan goi vao lop / duyet dang ky).
CREATE INDEX IF NOT EXISTS idx_tuition_plans_partner_active
    ON tuition_plans(partner_id)
    WHERE effective_to IS NULL;

-- ─────────────────────────────────────────────────────────────────
-- N—N: 1 lop chao nhieu goi (vd "1 buoi/tuan" vs "2 buoi/tuan"), staff CHON
-- goi luc duyet dang ky — xem TUITION_PLAN.md §3.3 cho ly do chon N—N thay
-- vi classes.tuition_plan_id 1—N.
-- ─────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS class_tuition_plans (
    class_id        INTEGER NOT NULL REFERENCES classes(id),
    tuition_plan_id INTEGER NOT NULL REFERENCES tuition_plans(id),
    -- Lop thang gia cua plan khi khac null — vd lop VIP cung goi nhung gia
    -- rieng.
    price_override  NUMERIC(18,2),
    PRIMARY KEY (class_id, tuition_plan_id)
);

-- ─────────────────────────────────────────────────────────────────
-- Khoan THAT phu huynh phai tra. Schema dung tu Pha 1 nhung CHUA co code nao
-- ghi/doc bang nay — Pha 2 moi noi vao luong duyet dang ky + payment-intent
-- (xem WHY o dau file). Snapshot moi thu — khong join lai plan/class ve sau
-- (plan co the da dong version, lop co the da doi ten).
-- ─────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS tuition_charges (
    id                       SERIAL PRIMARY KEY,
    partner_id               INTEGER NOT NULL REFERENCES partners(id),
    registration_request_id  INTEGER NOT NULL REFERENCES registration_requests(id),
    student_id               INTEGER NOT NULL REFERENCES students(id),
    parent_id                INTEGER REFERENCES parents(id),
    class_id                 INTEGER NOT NULL REFERENCES classes(id),
    tuition_plan_id          INTEGER REFERENCES tuition_plans(id),

    class_name_snapshot      VARCHAR(255),
    plan_name_snapshot       VARCHAR(255),
    sessions                 INTEGER,

    base_amount              NUMERIC(18,2) NOT NULL,
    discount_amount          NUMERIC(18,2) NOT NULL DEFAULT 0,
    discount_reason          VARCHAR(255),
    total_amount             NUMERIC(18,2) NOT NULL,
    currency_code            VARCHAR(3) NOT NULL,

    due_date                 DATE,
    note                     TEXT,
    -- DRAFT | DUE | PAID | CANCELLED. CO Y khong co OVERDUE/PAYMENT_PENDING
    -- luu san — ca 2 deu la ham dan xuat (due_date < now() / co intent PENDING
    -- chua het han), xem TUITION_PLAN.md §3.2 diem 2-3.
    status                   VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    paid_at                  TIMESTAMP,
    invoice_id               INTEGER REFERENCES invoices(id),

    created_at               TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by               INTEGER
);

-- Chong tao trung khi staff bam duyet 2 lan cho cung 1 dang ky.
CREATE UNIQUE INDEX IF NOT EXISTS ux_tuition_charge_active_per_registration
    ON tuition_charges(registration_request_id)
    WHERE status <> 'CANCELLED';
