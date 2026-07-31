-- ============================================================================
-- Affiliate — phan loai Ca nhan/To chuc + ho so day du (dia chi, ngan hang,
-- phap ly) + KYC gate rieng khoi status hoat dong + khau tru thue tren payout.
--
-- Chua co affiliate account nao that trong production (P1 vua len prod,
-- chua co KOL nao duyet That), nen KHONG backfill du lieu cu — ALTER thang,
-- khong giu cot lai de tuong thich nguoc.
-- ============================================================================

-- ----------------------------------------------------------------------------
-- entity_kind — tu cach phap ly, TRUC DOC LAP voi referrer_type (referrer_type
-- tra loi "chu the nay la ai trong he thong" - PARTNER/INVESTMENT/STANDALONE;
-- entity_kind tra loi "tu cach phap ly gi" - 1 Partner van co the la cong ty,
-- 1 STANDALONE van co the la agency). Gop chung se de tao to hop PARTNER_ORG/
-- PARTNER_INDIV... roi vo khi them chu the moi.
-- ----------------------------------------------------------------------------
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS entity_kind VARCHAR(20) NOT NULL DEFAULT 'INDIVIDUAL'; -- INDIVIDUAL | ORGANIZATION

-- ----------------------------------------------------------------------------
-- Dia chi — dung chung ca 2 tu cach (ca nhan: noi o, to chuc: tru so).
-- ----------------------------------------------------------------------------
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS address_line VARCHAR(255),
    ADD COLUMN IF NOT EXISTS ward VARCHAR(100),
    ADD COLUMN IF NOT EXISTS district VARCHAR(100),
    ADD COLUMN IF NOT EXISTS province VARCHAR(100),
    ADD COLUMN IF NOT EXISTS country_code VARCHAR(2),
    ADD COLUMN IF NOT EXISTS postal_code VARCHAR(20);

-- ----------------------------------------------------------------------------
-- Phap ly CA NHAN — chi dung khi entity_kind=INDIVIDUAL.
-- ----------------------------------------------------------------------------
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS id_number VARCHAR(50),        -- CCCD/ho chieu
    ADD COLUMN IF NOT EXISTS id_issued_date DATE,
    ADD COLUMN IF NOT EXISTS id_issued_place VARCHAR(255),
    ADD COLUMN IF NOT EXISTS date_of_birth DATE;

-- ----------------------------------------------------------------------------
-- Phap ly TO CHUC — chi dung khi entity_kind=ORGANIZATION.
-- legal_name khac display_name: display_name la ten thuong goi tren UI/mail,
-- legal_name la ten dung tren giay dang ky kinh doanh (co the dai/khac hoan
-- toan, vd "CONG TY TNHH..." vs ten thuong hieu ngan gon).
-- ----------------------------------------------------------------------------
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS legal_name VARCHAR(255),
    ADD COLUMN IF NOT EXISTS business_reg_no VARCHAR(50),
    ADD COLUMN IF NOT EXISTS rep_name VARCHAR(255),
    ADD COLUMN IF NOT EXISTS rep_title VARCHAR(100);

-- ----------------------------------------------------------------------------
-- Ngan hang — tach cot THAT thay vi bank_info TEXT-JSON cu (mirror
-- Partner.bankAccounts nhung Partner can NHIEU tai khoan, affiliate chi chi
-- vao DUNG 1 tai khoan nen JSON o day khong can thiet va khong query/validate
-- duoc). Xoa thang bank_info vi CHUA CO du lieu that nao can backfill.
-- ----------------------------------------------------------------------------
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS bank_name VARCHAR(255),
    ADD COLUMN IF NOT EXISTS bank_account_no VARCHAR(50),
    ADD COLUMN IF NOT EXISTS bank_account_holder VARCHAR(255),
    ADD COLUMN IF NOT EXISTS bank_branch VARCHAR(255),
    ADD COLUMN IF NOT EXISTS swift_code VARCHAR(20);        -- KOL quoc te (SG/MY...) can SWIFT/BIC

ALTER TABLE affiliate_accounts DROP COLUMN IF EXISTS bank_info;

-- ----------------------------------------------------------------------------
-- Thue khau tru tai nguon — % gio truoc khi chi (mac dinh de trong, service
-- goi y 10 cho INDIVIDUAL / 0 cho ORGANIZATION luc admin tao account, admin
-- sua duoc tuy tung hop dong/quoc gia).
-- ----------------------------------------------------------------------------
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS withholding_percent NUMERIC(5,2);

-- ----------------------------------------------------------------------------
-- kyc_status — TACH KHOI status. status=ACTIVE quyet dinh duoc gioi thieu
-- khach + an hoa hong (khong doi). kyc_status quyet dinh duoc CHI TIEN: chan
-- o mark-paid, khong chan o attribute()/accrue*() de KOL van chay chuong
-- trinh binh thuong trong luc bo sung giay to, khong mat khach vi thieu ho so.
-- ----------------------------------------------------------------------------
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS kyc_status VARCHAR(20) NOT NULL DEFAULT 'NONE'; -- NONE | SUBMITTED | VERIFIED | REJECTED

-- ============================================================================
-- affiliate_documents — chung tu ho so, tach bang vi moi loai tep can trang
-- thai tham dinh RIENG (duyet CCCD nhung bat nop lai DKKD) va danh sach loai
-- tep se con them, nhet cot rieng se moi lan them 1 loai lai phai migrate.
-- ============================================================================
CREATE TABLE IF NOT EXISTS affiliate_documents (
    id BIGSERIAL PRIMARY KEY,
    affiliate_id BIGINT NOT NULL REFERENCES affiliate_accounts(id),
    doc_type VARCHAR(30) NOT NULL,        -- ID_FRONT | ID_BACK | BUSINESS_LICENSE | TAX_CERT | BANK_CONFIRMATION | CONTRACT
    file_url VARCHAR(500) NOT NULL,
    uploaded_at TIMESTAMP NOT NULL DEFAULT NOW(),
    verified_at TIMESTAMP,
    verified_by_user_id INT,
    reject_reason VARCHAR(255)
);
CREATE INDEX IF NOT EXISTS IX_affiliate_documents_affiliate ON affiliate_documents(affiliate_id);

-- ============================================================================
-- affiliate_payouts — khau tru thue tai nguon. total_amount (da co) GIU
-- NGUYEN nghia GOP (tong commissionAmount) - day cung la con so "CHI - hoa
-- hong" tren /admin/system/revenue (MoovPark chi ho tien thue cho KOL, khong
-- phai MoovPark giu, nen chi phi nen tang KHONG doi). withholding_amount +
-- net_amount la SO THUC SU chuyen khoan, chi anh huong man payout/mail.
-- ============================================================================
ALTER TABLE affiliate_payouts
    ADD COLUMN IF NOT EXISTS withholding_percent NUMERIC(5,2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS withholding_amount BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS net_amount BIGINT;

-- Backfill khong can thiet cho row cu (chua co payout that nao tren prod tinh
-- den thoi diem viet migration nay), nhung de an toan neu co: net=total gross
-- (khau tru=0) - dong bo voi hanh vi truoc khi co cot nay.
UPDATE affiliate_payouts SET net_amount = total_amount WHERE net_amount IS NULL;
ALTER TABLE affiliate_payouts ALTER COLUMN net_amount SET NOT NULL;
