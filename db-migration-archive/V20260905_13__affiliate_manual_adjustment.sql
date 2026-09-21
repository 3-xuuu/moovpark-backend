-- ============================================================================
-- Affiliate: dong hoa hong DIEU CHINH TAY (A3 + A4).
--
-- VAN DE (3 benh, 1 thuoc):
--   1. Hoan tien/chargeback sau khi commission da PAID -> khong ghi nhan duoc,
--      so sach lech. Model da chua san commission_amount AM tu dau (xem comment
--      trong V20260728_01) nhung chua bao gio co duong tao ra no.
--   2. Admin bam nham "tu choi" -> mat vinh vien dong hoa hong, khong tao lai
--      duoc (accrueSaas idempotent theo invoice, chi chay 1 lan).
--   3. Deal chot ngoai he thong / thuong them -> khong co cach ghi.
--
-- WHY referral_id + source_ref_id phai nullable?
-- -> Dong dieu chinh tay khong nhat thiet gan voi 1 khach cu the (vd thuong
--    chien dich) va khong den tu invoice/royalty nao ca. Bat buoc gan bua 1 gia
--    tri se lam ban du lieu doi soat.
--
-- WHY unique index phai thanh PARTIAL?
-- -> UX_affiliate_commissions_source(source_type, source_ref_id, COALESCE(period,''))
--    la hang rao chong ghi trung cho accrual TU DONG. Dong tay co source_ref_id
--    NULL -> moi dong tay thu 2 tro di se dung index nay (NULL trong unique index
--    Postgres duoc coi la phan biet, nhung COALESCE(period,'') + source_ref_id
--    NULL van tao rui ro va y nghia rang buoc thi sai han). Admin CO QUYEN tao
--    nhieu dong dieu chinh cho cung 1 affiliate — do la nghiep vu binh thuong.
--    Loai han MANUAL_ADJUSTMENT ra khoi rang buoc, giu nguyen hieu luc cho 2
--    nguon tu dong.
-- ============================================================================
ALTER TABLE affiliate_commissions ALTER COLUMN referral_id DROP NOT NULL;
ALTER TABLE affiliate_commissions ALTER COLUMN source_ref_id DROP NOT NULL;

-- Ly do dieu chinh (bat buoc o tang API) + ai bam — dong tay khong co invoice
-- de truy nguoc nen ban than dong phai tu mang du dau vet audit.
ALTER TABLE affiliate_commissions
    ADD COLUMN IF NOT EXISTS note VARCHAR(255);

ALTER TABLE affiliate_commissions
    ADD COLUMN IF NOT EXISTS created_by_user_id INT;

DROP INDEX IF EXISTS UX_affiliate_commissions_source;
CREATE UNIQUE INDEX UX_affiliate_commissions_source
    ON affiliate_commissions(source_type, source_ref_id, COALESCE(period, ''))
    WHERE source_type <> 'MANUAL_ADJUSTMENT';
