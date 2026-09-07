-- ============================================================================
-- V20260907_03: manual_payment_proofs — fallback chuyen khoan tay khi trung
--   tam CHUA connect cong thanh toan (PayOS/VNPAY/Stripe).
--
-- WHY bang RIENG, dung sourceType/sourceRefId generic (mirror
--   tuition_payment_intents) thay vi tai dung chinh bang do?
--   tuition_payment_intents gan chat voi 1 TuitionPaymentProvider (PayOS/
--   VNPAY/Stripe) va toVendorAmount() cua tung gateway that — khong co
--   "gateway" nao cho luong tay. Nhoi provider=MANUAL vao do se bat
--   TuitionPaymentGatewayResolver phai co 1 bean gia cho MANUAL, ma logic
--   xac nhan lai hoan toan khac (staff tu mat nhin anh, khong co webhook nao
--   bao ve). Tach bang rieng + interface rieng (ManualPaymentApplier) sach
--   hon la ep chung 1 abstraction cho 2 the gioi khac han nhau.
--
-- Dung LAI dung TuitionPaymentSourceType (TUITION_CHARGE, MOOVPASS_TOPUP) —
-- khong tao enum moi, vi day la CUNG mot nguon tien, chi khac duong xac
-- nhan (cong tu dong vs anh + nguoi duyet).
--
-- State machine: PENDING (PH upload) -> CONFIRMED (staff xac nhan da nhan
-- tien, ap dung side-effect y het applyOnlinePayment) hoac REJECTED (staff
-- tu choi, PH nop lai anh khac duoc — REJECTED khong chan submit moi).
-- ============================================================================

CREATE TABLE IF NOT EXISTS manual_payment_proofs (
    id                     SERIAL PRIMARY KEY,

    -- TUITION_CHARGE | MOOVPASS_TOPUP (tai dung TuitionPaymentSourceType).
    source_type            VARCHAR(30) NOT NULL,
    source_ref_id          INTEGER NOT NULL,

    partner_id             INTEGER NOT NULL REFERENCES partners(id),
    parent_id              INTEGER REFERENCES parents(id),

    -- Snapshot SO TIEN PHAI TRA tai thoi diem nop — doc tu chinh nguon
    -- (TuitionCharge.totalAmount / MoovPassTopUpRequest.totalAmount), KHONG
    -- nhan tu client. Staff doi chieu anh chuyen khoan voi 2 cot nay.
    amount                 NUMERIC(18,2) NOT NULL,
    currency_code          VARCHAR(3) NOT NULL,

    -- STK trung tam da hien cho PH luc nop — snapshot JSON, mirror
    -- invoices.bank_info_snapshot (PH doi/xoa STK sau khong lam sai lech
    -- lich su).
    bank_account_snapshot  JSONB,

    proof_url              TEXT NOT NULL,
    note                   TEXT,

    -- PENDING | CONFIRMED | REJECTED.
    status                 VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reject_reason          VARCHAR(255),

    submitted_at           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at            TIMESTAMP,
    reviewed_by            INTEGER,

    created_at             TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 1 nguon (vd 1 TuitionCharge) chi co toi da 1 anh DANG CHO DUYET cung luc —
-- chan PH nop lien tuc tao hang dai trung. REJECTED/CONFIRMED la trang thai
-- KET THUC, khong tinh vao day — nop lai sau khi bi tu choi la binh thuong.
CREATE UNIQUE INDEX IF NOT EXISTS ux_manual_proof_pending_per_source
    ON manual_payment_proofs(source_type, source_ref_id)
    WHERE status = 'PENDING';

-- Hang cho duyet cua 1 center (tab admin) + lich su cua 1 phu huynh (man app).
CREATE INDEX IF NOT EXISTS idx_manual_proof_partner_status
    ON manual_payment_proofs(partner_id, status);

CREATE INDEX IF NOT EXISTS idx_manual_proof_parent
    ON manual_payment_proofs(parent_id);
