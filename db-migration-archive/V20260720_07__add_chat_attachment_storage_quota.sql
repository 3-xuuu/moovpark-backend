-- ============================================================================
-- V20260720_07: Chat attachment storage quota + retention theo gói.
--
-- BOI CANH: chi phi luu GCS cho dinh kem chat (Phase 5 cua ke hoach storage-cost).
--   Bien chi phi thanh chieu ban hang thay vi chi cat giam:
--     1. max_storage_mb: tran dung luong dinh kem chat theo goi, cung co che voi
--        max_students/max_teachers... (xem PlanQuotaValidator, QuotaResource).
--     2. attachment_retention_days: sau bao nhieu ngay thi dinh kem CU bi xoa
--        (giu nguyen text tin nhan, chi xoa file + null attachment_url/type/name).
--        NULL = giu vinh vien (khong bao gio tu xoa).
--
--   Trial 1GB / 90 ngay, Professional 20GB / 1 nam, Hyper License unlimited / vinh vien.
--
-- messages.attachment_size_bytes: can de PlanQuotaValidator SUM dung luong dang
--   dung theo root tenant (mirror StaffRepository.countByRootScope). Ghi nhan
--   KICH THUOC FILE GOC nguoi dung chon (MultipartFile.getSize()), khong phai
--   kich thuoc sau resize/re-encode tren GCS — don gian hoa (khong doi FileService
--   interface dang dung chung cho banner/gallery/showcase), chap nhan quota hoi
--   conservative (dem nhieu hon dung luong that su chiem tren GCS mot chut).
-- ============================================================================

ALTER TABLE plan_limits
    ADD COLUMN IF NOT EXISTS max_storage_mb INTEGER NOT NULL DEFAULT -1,
    ADD COLUMN IF NOT EXISTS attachment_retention_days INTEGER;

ALTER TABLE messages
    ADD COLUMN IF NOT EXISTS attachment_size_bytes BIGINT;

UPDATE plan_limits pl
SET max_storage_mb = 1024, attachment_retention_days = 90, updated_at = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id AND sp.code = 'TRIAL'
  AND (pl.max_storage_mb IS DISTINCT FROM 1024 OR pl.attachment_retention_days IS DISTINCT FROM 90);

UPDATE plan_limits pl
SET max_storage_mb = 20480, attachment_retention_days = 365, updated_at = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id AND sp.code = 'PROFESSIONAL'
  AND (pl.max_storage_mb IS DISTINCT FROM 20480 OR pl.attachment_retention_days IS DISTINCT FROM 365);

UPDATE plan_limits pl
SET max_storage_mb = -1, attachment_retention_days = NULL, updated_at = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id AND sp.code = 'HYPER_LICENSING'
  AND pl.max_storage_mb IS DISTINCT FROM -1;
