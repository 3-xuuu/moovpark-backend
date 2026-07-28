-- ============================================================================
-- allow_affiliate — feature gate: goi co duoc LAM affiliate (kiem hoa hong khi
-- gioi thieu khach moi) hay khong. KHONG anh huong viec "duoc gioi thieu" —
-- khach moi duoc gan referral binh thuong du dang Trial.
--
-- WHY DEFAULT true + chi ha false cho TRIAL (mirror V20260623_05 pattern)?
-- -> Trial free 3 thang tu dang ky cong khai la be mat farm ro nhat (tao N tai
--    khoan trial, tu gioi thieu vong tron de an hoa hong). Chan tai nguon: chi
--    goi TRA TIEN dang hieu luc moi duoc kiem hoa hong.
-- ============================================================================

ALTER TABLE plan_limits
    ADD COLUMN IF NOT EXISTS allow_affiliate BOOLEAN NOT NULL DEFAULT true;

UPDATE plan_limits pl
SET allow_affiliate = false,
    updated_at      = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id
  AND sp.code = 'TRIAL';
