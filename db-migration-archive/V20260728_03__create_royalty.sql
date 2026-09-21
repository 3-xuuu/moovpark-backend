-- ============================================================================
-- Royalty module — tien de cho Affiliate Luong 2 (MoovOS Franchise/Scale-up).
--
-- WHY tach khoi affiliate_*?
-- -> Royalty (MoovPark thu 5% doanh thu trung tam nhuong quyen) la nghiep vu
--    doc lap voi affiliate — no ton tai DU KHONG co chuong trinh gioi thieu
--    nao. Affiliate Luong 2 chi la 1 PHEP NHAN cuoi cung tren ket qua royalty
--    da THU THANH CONG (status COLLECTED). Xem AffiliateService.accrueRoyalty.
--
-- WHY 3 trang thai DRAFT->CLOSED->COLLECTED (bo INVOICED so voi phac thao dau)?
-- -> MVP: admin chua tich hop API xuat hoa don rieng cho royalty (khac han
--    hoa don SaaS da co VNPay). Don gian hoa con 3 trang thai du dung: DRAFT
--    (dang doi soat, so lieu con doi), CLOSED (chot so, bat bien), COLLECTED
--    (da thu tien that, kich hoat affiliate).
-- ============================================================================

CREATE TABLE platform_fee_rules (
    id BIGSERIAL PRIMARY KEY,
    -- NULL = quy tac MAC DINH toan he thong. Khong NULL = ghi de rieng cho 1
    -- partner (Complex/Center Hyper License) co dam phan ty le khac 5% chuan.
    partner_id INT,
    fee_percent NUMERIC(5,2) NOT NULL,
    valid_from TIMESTAMP NOT NULL DEFAULT NOW(),
    valid_to TIMESTAMP,
    is_active BOOLEAN NOT NULL DEFAULT true,
    note VARCHAR(255),
    created_by_user_id INT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IX_platform_fee_rules_partner ON platform_fee_rules(partner_id, valid_from);

-- ============================================================================
-- royalty_periods — 1 row = doi soat royalty cua 1 partner trong 1 thang.
-- UNIQUE(partner_id, period) — chi 1 ky doi soat/thang/partner, tranh chot
-- trung sinh 2 lan hoa hong affiliate cho cung 1 thang.
-- ============================================================================
CREATE TABLE royalty_periods (
    id BIGSERIAL PRIMARY KEY,
    partner_id INT NOT NULL,
    period CHAR(7) NOT NULL, -- 'YYYY-MM'
    -- Snapshot tai lan tinh GAN NHAT. DRAFT: tinh lai moi lan admin mo trang
    -- (doanh thu thang con dang phat sinh). CLOSED/COLLECTED: dong bang vinh vien.
    gross_snapshot BIGINT NOT NULL DEFAULT 0,
    adjustment_total BIGINT NOT NULL DEFAULT 0,
    fee_rate_snapshot NUMERIC(5,2) NOT NULL DEFAULT 0,
    fee_amount BIGINT NOT NULL DEFAULT 0,
    currency VARCHAR(10) NOT NULL DEFAULT 'VND',
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT', -- DRAFT | CLOSED | COLLECTED
    closed_by_user_id INT,
    closed_at TIMESTAMP,
    collected_at TIMESTAMP,
    proof_url VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE UNIQUE INDEX UX_royalty_periods_partner_period ON royalty_periods(partner_id, period);
CREATE INDEX IX_royalty_periods_status ON royalty_periods(status);

-- ============================================================================
-- royalty_adjustments — but toan dieu chinh thu cong khi doi soat (doanh thu
-- ngoai revenue_ledger: hoc phi thu tay, dich vu ngoai luong dang ky...).
-- Chi cong/tru duoc khi period con DRAFT (enforce o service layer).
-- ============================================================================
CREATE TABLE royalty_adjustments (
    id BIGSERIAL PRIMARY KEY,
    period_id BIGINT NOT NULL REFERENCES royalty_periods(id),
    amount BIGINT NOT NULL, -- co the am (giam doanh thu doi soat)
    reason VARCHAR(255) NOT NULL,
    created_by_user_id INT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IX_royalty_adjustments_period ON royalty_adjustments(period_id);
