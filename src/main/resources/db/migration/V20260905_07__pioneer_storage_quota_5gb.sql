-- T03: gói Pioneer/Trial 1 năm dùng chung 5GB cho file chat và file bài học.
-- Migration cũ seed Trial ở 1GB; đồng bộ lại đúng quyền lợi Pioneer hiện hành.
UPDATE plan_limits pl
SET max_storage_mb = 5120,
    updated_at = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id
  AND sp.code = 'TRIAL'
  AND pl.max_storage_mb IS DISTINCT FROM 5120;
