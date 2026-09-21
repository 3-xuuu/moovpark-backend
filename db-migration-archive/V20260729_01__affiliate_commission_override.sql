-- ============================================================================
-- % hoa hong RIENG tung affiliate — de len muc chung cua affiliate_rules.
--
-- WHY khong them affiliate_id vao affiliate_rules?
-- -> affiliate_rules la APPEND-ONLY va mo ta CHUONG TRINH (dong san pham nao
--    dang tra hoa hong, tra bao nhieu ky, hieu luc tu/den bao gio). Nhet
--    affiliate_id vao do se nhan ban toan bo row rule cho tung KOL, va moi lan
--    dam phan lai voi 1 nguoi lai de them 1 row lich su TOAN CUC.
--    Muc rieng la dieu khoan HOP DONG voi 1 nguoi → thuoc ve account.
--
-- Lich su hoa hong VAN bat dong khi doi muc: affiliate_commissions luon
-- snapshot commission_percent tai thoi diem accrue.
--
-- NULL/0 = an theo rule chung (hanh vi cu — moi account hien tai deu NULL).
-- Rule chung VAN phai ton tai du co override: no la cong tac bat/tat chuong
-- trinh + nguon cua recurring_months. Override chi thay con so %.
-- ============================================================================
ALTER TABLE affiliate_accounts
    ADD COLUMN IF NOT EXISTS commission_percent_override NUMERIC(5,2);
