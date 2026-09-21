-- ============================================================================
-- V20260623_04: Đổi tên hiển thị gói "Hyper Licensing" → "Hyper License".
--   Tên gói = sản phẩm khách chọn → danh từ gọn ("a license you buy") hợp hơn
--   "Hyper Licensing" (mô tả mô hình). Mô hình nhượng quyền đã nằm ở description.
--   PlanType.fromDisplayName giữ alias "Hyper Licensing" cũ → data cũ vẫn resolve.
-- ============================================================================

UPDATE subscription_plans
SET display_name = 'Hyper License',
    updated_at   = NOW()
WHERE code = 'HYPER_LICENSING';

-- Partner.plan_name lưu displayName → migrate sang tên mới.
UPDATE partners
SET plan_name = 'Hyper License'
WHERE plan_name = 'Hyper Licensing';
