-- ============================================================================
-- Va lo hong khau tru thue TNCN: tai khoan doi tac dang de TRONG muc khau tru.
--
-- VAN DE: co 2 duong tao tai khoan doi tac.
--   - Admin tao tay  -> co dat muc mac dinh (10% ca nhan / 0% to chuc).
--   - KOL tu dang ky -> KHONG dat gi, cot de NULL.
-- Toi luc lap phieu chi, NULL bi hieu thanh 0% => moi KOL ca nhan tu dang ky
-- duoc chuyen NGUYEN SO GOP, MoovPark khong khau tru dong thue TNCN nao.
--
-- Sau migration nay:
--   - Ca 2 duong tao tai khoan deu dat muc ngay tu dau (xem AffiliateWithholding).
--   - Lap phieu chi CHAN lai neu con gap NULL, thay vi lang le tinh 0%.
-- Nen row NULL chi con la du lieu cu — backfill mot lan o day la du.
--
-- WHY 10 cho ca nhan / 0 cho to chuc?
-- -> Dieu 25 Thong tu 111/2013/TT-BTC: to chuc chi tra thu nhap cho ca nhan
--    KHONG ky hop dong lao dong phai khau tru 10%. To chuc nhan tien thi tu ke
--    khai thue TNDN va xuat hoa don, khong khau tru TNCN.
--
-- LUU Y: day la muc GOI Y chung. Ca nhan khong cu tru, ca nhan co ban cam ket
-- 08/CK-TNCN, ho kinh doanh co ma so thue rieng deu co ty le khac — phai sua
-- tay tren tung ho so, migration nay khong doan thay duoc.
-- ============================================================================

UPDATE affiliate_accounts
SET withholding_percent = CASE
        WHEN entity_kind = 'ORGANIZATION' THEN 0
        ELSE 10
    END
WHERE withholding_percent IS NULL;
