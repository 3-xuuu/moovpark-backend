-- ============================================================================
-- V20260907_02: moov_pass_topup_requests — phu huynh XIN nap them buoi vao the
--   Session Pass, staff duyet moi cho tra tien (docs/TUITION_PLAN.md Pha 3).
--
-- WHY doi huong sang co duyet? Ban dau lam thang "PH bam la sinh link tra
--   ngay" (mirror TuitionCharge tu phuc vu). User chan lai: staff phai tu van
--   truoc khi cho nap buoi, khong duoc de PH tu y. Vi chua push len prod nen
--   go sach luong cu, khong giu lai code chet.
--
-- WHY bang RIENG, khong tai dung tuition_charges?
--   tuition_charges gan voi 1 registration_request_id NOT NULL — khong khop
--   nguon nay (gan voi 1 moov_pass_key_id). Ep chung 1 bang se phai nullable
--   hoa nua bang cot cua ben kia, kho doc hon la tach rieng.
--
-- State machine: PENDING (PH xin) -> APPROVED (staff chot so buoi + gia, mo
--   duong tra tien) -> PAID (webhook cong buoi that). Hoac PENDING -> REJECTED.
--   Unit_price/base_amount/discount/total_amount deu NULL luc PENDING — CHUA
--   co gia nao duoc chot, mirror tuition_charges KHONG luu OVERDUE (ham dan
--   xuat) nhung o day nguoc lai: gia la HANH DONG staff phai lam, khong tinh
--   duoc truoc.
-- ============================================================================

CREATE TABLE IF NOT EXISTS moov_pass_topup_requests (
    id                   SERIAL PRIMARY KEY,
    partner_id           INTEGER NOT NULL REFERENCES partners(id),
    moov_pass_key_id     INTEGER NOT NULL REFERENCES moov_pass_keys(id),
    parent_id            INTEGER REFERENCES parents(id),
    student_id           INTEGER REFERENCES students(id),

    -- So buoi PH xin luc tao request — chi de hien thi/tham khao, KHONG phai
    -- so se cong vao the (staff co the chot khac di sau tu van).
    requested_sessions   INTEGER NOT NULL,

    -- 4 cot duoi CHOT LUC STAFF DUYET (approve), khong phai luc PH xin — gia
    -- co the doi giua 2 thoi diem, va day la thoi diem cam ket thuc su, mirror
    -- dung TuitionChargeServiceImpl.generateForRegistration snapshot gia luc
    -- staff bam, khong phai luc PH tao don.
    approved_sessions    INTEGER,
    unit_price           NUMERIC(18,2),
    currency_code        VARCHAR(3),
    base_amount          NUMERIC(18,2),
    discount_amount      NUMERIC(18,2) NOT NULL DEFAULT 0,
    discount_reason      VARCHAR(255),
    total_amount         NUMERIC(18,2),

    -- PENDING | APPROVED | REJECTED | PAID.
    status               VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reject_reason        VARCHAR(255),

    requested_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at          TIMESTAMP,
    approved_by          INTEGER,
    paid_at              TIMESTAMP,

    created_at           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 1 the chi co toi da 1 request DANG SONG (PENDING cho duyet, hoac APPROVED
-- cho tra tien) tai 1 thoi diem — chan PH bam xin nhieu lan tao ra 1 dong
-- request giam sat. REJECTED/PAID la trang thai KET THUC nen khong tinh vao
-- day, PH xin lai duoc binh thuong.
CREATE UNIQUE INDEX IF NOT EXISTS ux_moovpass_topup_active_per_key
    ON moov_pass_topup_requests(moov_pass_key_id)
    WHERE status IN ('PENDING', 'APPROVED');

-- Truy van nong nhat: hang cho duyet cua 1 center (tab admin) + lich su cua
-- 1 phu huynh (man app).
CREATE INDEX IF NOT EXISTS idx_moovpass_topup_partner_status
    ON moov_pass_topup_requests(partner_id, status);

CREATE INDEX IF NOT EXISTS idx_moovpass_topup_parent
    ON moov_pass_topup_requests(parent_id);
