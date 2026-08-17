-- ============================================================================
-- V20260816_03: tuition_payment_intents — "khoan cho thu" hoc phi qua cong
--   thanh toan online (PayOS truoc). Day la manh ghep con thieu de webhook co
--   cai ma KHOP VAO — xem PAYMENT_PLAN.md §7.7.
--
-- WHY can bang MOI, khong tai dung `invoices`?
--   `invoices` hien CHI ton tai o trang thai CONFIRMED — duoc TAO RA tai thoi
--   diem staff xac nhan da thay tien (RegistrationServiceImpl.
--   createConfirmedInvoice build thang status=CONFIRMED). Khong he co khai
--   niem "hoa don cho thanh toan". Doi ngu nghia cot `invoices.status` sang
--   co PENDING se dung vao MOI cho dang doc bang do (doanh thu, ke toan,
--   royalty PlatformFeeCalculator dem invoice CONFIRMED...) — rui ro lan rong
--   hon nhieu so voi them 1 bang rieng cho dung 1 viec.
--
-- WHY id la BIGSERIAL (khong phai SERIAL)?
--   id nay dung THANG lam `orderCode` gui PayOS — spec PayOS yeu cau kieu so
--   (Long), khong nhan chuoi alphanumeric nhu vnp_TxnRef. Dung id tu tang cua
--   chinh bang nay = duy nhat tu nhien, khong can sinh ma rieng.
--
-- WHY MOI lan tao link = 1 DONG MOI (khong update dong cu)?
--   orderCode da gui sang PayOS thi khong tai su dung duoc (PayOS tu choi ma
--   trung). Link het han / staff go sai so tien -> phai tao link moi = dong
--   moi. Giu lai dong cu cho audit "da tung tao nhung khong ai tra".
--   => KHONG dat UNIQUE tren (source_type, source_ref_id).
--
-- WHY source_type + source_ref_id (khong phai registration_request_id FK
-- cung ngay tu dau)?
--   Mirror dung pattern `revenue_ledger` (source_ref_id doi y nghia theo
--   source_type, KHONG FK cung vi tro toi NHIEU bang khac nhau). Online
--   payment se khong chi phuc vu registration (hoc phi) — con GuestOrder (ve
--   khach le), EventRegistration... deu can 1 "khoan cho thu" y het the nay.
--   Tong quat hoa TU LUC schema con trong (bang nay chua co dong nao trong
--   prod, migration chua tung chay that) re hon nhieu so voi migrate sau khi
--   da co du lieu that.
--
-- WHY snapshot ca cac field hoa don VAT (company_name/tax_code/...)?
--   Luc webhook bao tien ve, KHONG con request cua staff nua — moi thu can de
--   dung Invoice phai duoc chot san tu luc tao link. Mirror dung cac field cua
--   ConfirmInvoiceRequest de luong tu dong tao ra Invoice GIONG HET luong tay.
-- ============================================================================

CREATE TABLE IF NOT EXISTS tuition_payment_intents (
    id                      BIGSERIAL PRIMARY KEY,
    -- source_type: 'REGISTRATION' hien tai la gia tri DUY NHAT (xem
    -- TuitionPaymentSourceType javadoc). source_ref_id doi y nghia theo
    -- source_type — vd REGISTRATION -> registration_requests.id.
    source_type             VARCHAR(30)   NOT NULL,
    source_ref_id           INTEGER       NOT NULL,
    partner_id              INTEGER       NOT NULL REFERENCES partners(id),
    provider                VARCHAR(20)   NOT NULL,
    amount                  NUMERIC(18,2) NOT NULL,
    -- So buoi HS thuc mua (mirror ConfirmInvoiceRequest.sessions). NULL -> BE
    -- tu resolve theo lop luc cap MoovPass. Chi co y nghia voi source_type
    -- REGISTRATION — cac source_type khac (sau nay) de NULL.
    sessions                INTEGER,
    note                    TEXT,

    -- Hoa don VAT — chot tu luc tao link, xem WHY o tren.
    invoice_requested       BOOLEAN       NOT NULL DEFAULT FALSE,
    company_name            VARCHAR(255),
    tax_code                VARCHAR(20),
    invoice_address         VARCHAR(255),
    invoice_email           VARCHAR(100),

    -- Du lieu tra ve tu cong thanh toan luc tao link.
    checkout_url            TEXT,
    payment_link_id         VARCHAR(255),

    -- PENDING -> PAID (webhook xac nhan) | CANCELLED (huy/het han).
    status                  VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    paid_at                 TIMESTAMP,
    paid_transaction_id     VARCHAR(100),

    created_at              TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              INTEGER
);

CREATE INDEX IF NOT EXISTS idx_tuition_payment_intents_source
    ON tuition_payment_intents(source_type, source_ref_id);
CREATE INDEX IF NOT EXISTS idx_tuition_payment_intents_status
    ON tuition_payment_intents(partner_id, status);

-- ============================================================================
-- invoices: them dau vet cong thanh toan.
--
-- WHY can 2 cot nay?
--   Invoice tao tu luong TAY co bang chung = anh chuyen khoan (payment_proof_url)
--   + STK nhan tien (bank_info_snapshot). Invoice tao tu luong CONG THANH TOAN
--   khong co ca hai — bang chung la ma giao dich ben cong. Khong co cho luu =
--   mat dau vet doi soat, hoac phai nhet vao `note` (ban, khong query duoc).
-- WHY nullable?
--   Toan bo invoice CU + moi invoice tao tay sau nay deu khong co gia tri nay.
-- ============================================================================

ALTER TABLE invoices
    ADD COLUMN IF NOT EXISTS payment_provider  VARCHAR(20),
    ADD COLUMN IF NOT EXISTS payment_reference VARCHAR(100);
