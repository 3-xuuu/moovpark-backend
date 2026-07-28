-- ============================================================================
-- Affiliate program — Doi tac gioi thieu khach mua goi Professional (P1).
--
-- Luong 2 (Scale-up/MoovOS Franchise, hoa hong dinh ky tren royalty) chua wire
-- o P1 (royalty module chua ton tai) nhung schema du field (product_line,
-- source_type, period) de khong phai migrate lai khi lam P4/P5.
--
-- WHY tach affiliate_accounts khoi partners?
-- -> referrer_type/referrer_ref_id chua PARTNER cho P1, nhung sau nay co the
--    la nha dau tu portal (INVESTMENT) hoac ca nhan khong co tenant (STANDALONE).
--    Tach bang rieng tranh phai ALTER partners hoac di FK cung.
-- ============================================================================

CREATE TABLE affiliate_accounts (
    id BIGSERIAL PRIMARY KEY,
    referrer_type VARCHAR(20) NOT NULL,   -- PARTNER | INVESTMENT | STANDALONE
    referrer_ref_id INT,                  -- NULL cho STANDALONE (khong gan tenant nao)
    code VARCHAR(12) NOT NULL,
    display_name VARCHAR(255) NOT NULL,
    email VARCHAR(100),
    phone VARCHAR(15),
    bank_info TEXT,                       -- jsonb-shaped JSON, mirror Partner.bankAccounts
    tax_id VARCHAR(20),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',  -- ACTIVE | SUSPENDED
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE UNIQUE INDEX UX_affiliate_accounts_code ON affiliate_accounts(code);
-- WHY partial unique (referrer_ref_id IS NOT NULL): STANDALONE co the co nhieu row
-- cung referrer_ref_id=NULL — Postgres deu coi NULL "phan biet" trong unique index
-- binh thuong nen khong can partial, nhung ghi ro de doc hieu chu y.
CREATE UNIQUE INDEX UX_affiliate_accounts_referrer
    ON affiliate_accounts(referrer_type, referrer_ref_id)
    WHERE referrer_ref_id IS NOT NULL;

-- ============================================================================
-- affiliate_rules — % hoa hong theo dong san pham, APPEND-ONLY (mirror plan_pricing).
-- Sua % = INSERT row moi + dong row cu (valid_to=now), KHONG UPDATE tai cho —
-- dam bao hoa hong da chot khong doi nguoc theo thoi gian.
-- ============================================================================
CREATE TABLE affiliate_rules (
    id BIGSERIAL PRIMARY KEY,
    product_line VARCHAR(30) NOT NULL,     -- SAAS_PROFESSIONAL | MOOVOS_FRANCHISE
    commission_percent NUMERIC(5,2) NOT NULL,
    -- Luong SaaS: 0 = 1 lan (chi lay khach moi). Luong Franchise: NULL = tron doi
    -- hop dong, N = gioi han N thang dinh ky.
    recurring_months INT,
    valid_from TIMESTAMP NOT NULL DEFAULT NOW(),
    valid_to TIMESTAMP,
    is_active BOOLEAN NOT NULL DEFAULT true,
    note VARCHAR(255),
    created_by_user_id INT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IX_affiliate_rules_product_line ON affiliate_rules(product_line, valid_from);

-- ============================================================================
-- affiliate_referrals — gan 1 khach (Partner/Investment) voi 1 affiliate.
-- Gan 1 LAN, VINH VIEN (UNIQUE theo referred) — khong the doi affiliate sau khi
-- da gan, khop yeu cau "hard-code" cua business.
-- ============================================================================
CREATE TABLE affiliate_referrals (
    id BIGSERIAL PRIMARY KEY,
    affiliate_id BIGINT NOT NULL REFERENCES affiliate_accounts(id),
    referred_type VARCHAR(20) NOT NULL,   -- PARTNER | INVESTMENT
    referred_ref_id INT NOT NULL,
    code_snapshot VARCHAR(12) NOT NULL,
    source VARCHAR(10) NOT NULL,          -- LINK | MANUAL | ADMIN
    landing_page VARCHAR(50),
    attributed_at TIMESTAMP NOT NULL DEFAULT NOW(),
    admin_override_by INT
);
CREATE UNIQUE INDEX UX_affiliate_referrals_referred
    ON affiliate_referrals(referred_type, referred_ref_id);
CREATE INDEX IX_affiliate_referrals_affiliate ON affiliate_referrals(affiliate_id);

-- ============================================================================
-- affiliate_commissions — 1 dong hoa hong (SaaS 1-lan hoac Franchise theo thang).
--
-- WHY UNIQUE (source_type, source_ref_id, period)?
-- -> Chong ghi trung khi callback VNPay ban 2 lan (webhook + return URL) hoac
--    khi chot royalty 2 lan cho cung 1 thang. period=NULL cho SaaS (source_ref_id
--    la invoice_subscriptions.id, tu no da unique trong pham vi SAAS_INVOICE).
-- ============================================================================
CREATE TABLE affiliate_commissions (
    id BIGSERIAL PRIMARY KEY,
    affiliate_id BIGINT NOT NULL REFERENCES affiliate_accounts(id),
    referral_id BIGINT NOT NULL REFERENCES affiliate_referrals(id),
    source_type VARCHAR(20) NOT NULL,      -- SAAS_INVOICE | FRANCHISE_ROYALTY
    source_ref_id BIGINT NOT NULL,
    period CHAR(7),                        -- 'YYYY-MM', NULL cho SAAS_INVOICE
    base_amount BIGINT NOT NULL,
    revenue_share_percent NUMERIC(5,2),    -- chi FRANCHISE_ROYALTY (vd 5.00)
    commission_percent NUMERIC(5,2) NOT NULL,
    commission_amount BIGINT NOT NULL,     -- co the AM (CLAWBACK), xem RevenueLedger pattern
    currency VARCHAR(10) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'HOLD',  -- HOLD | APPROVED | PAID | REJECTED | CLAWBACK
    hold_until TIMESTAMP,
    payout_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE UNIQUE INDEX UX_affiliate_commissions_source
    ON affiliate_commissions(source_type, source_ref_id, COALESCE(period, ''));
CREATE INDEX IX_affiliate_commissions_affiliate ON affiliate_commissions(affiliate_id, status);

-- ============================================================================
-- affiliate_payouts — chi tien gop nhieu commission cung currency cho 1 affiliate.
-- ============================================================================
CREATE TABLE affiliate_payouts (
    id BIGSERIAL PRIMARY KEY,
    affiliate_id BIGINT NOT NULL REFERENCES affiliate_accounts(id),
    currency VARCHAR(10) NOT NULL,
    total_amount BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',  -- DRAFT | PAID
    bank_info_snapshot TEXT,
    proof_url VARCHAR(500),
    note VARCHAR(255),
    paid_at TIMESTAMP,
    admin_id INT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IX_affiliate_payouts_affiliate ON affiliate_payouts(affiliate_id);

ALTER TABLE affiliate_commissions
    ADD CONSTRAINT FK_affiliate_commissions_payout
    FOREIGN KEY (payout_id) REFERENCES affiliate_payouts(id);

-- ============================================================================
-- affiliate_clicks_daily — dem click GOP THEO NGAY (khong luu tung click rieng)
-- de tranh phinh bang + de bot bom so lieu. Dashboard doi tac van du hien thi.
-- ============================================================================
CREATE TABLE affiliate_clicks_daily (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(12) NOT NULL,
    landing VARCHAR(50) NOT NULL,
    click_date DATE NOT NULL,
    click_count INT NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX UX_affiliate_clicks_daily
    ON affiliate_clicks_daily(code, landing, click_date);
