-- V20260911_09: feature toggle allow_payroll — bảng lương là tính năng gói trả phí.
--
-- WHY DEFAULT true + chỉ TRIAL = false: cùng pattern allow_tenant_academy (V20260806_05).
-- Gate chỉ chặn THAO TÁC GHI (ký lương, tạo kỳ, thêm dòng, khoá/duyệt/chi, quy tắc);
-- đọc/xuất vẫn mở để tenant Trial đã nhập dữ liệu không mất quyền xem.
ALTER TABLE plan_limits
    ADD COLUMN IF NOT EXISTS allow_payroll BOOLEAN NOT NULL DEFAULT true;

UPDATE plan_limits pl
SET allow_payroll = false,
    updated_at    = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id
  AND sp.code = 'TRIAL'
  AND pl.allow_payroll IS DISTINCT FROM false;
