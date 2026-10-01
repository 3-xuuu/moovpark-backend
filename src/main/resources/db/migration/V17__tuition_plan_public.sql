-- V17 — Học phí trên website trung tâm (chốt 2026-10-01, docs/ROLE_FUNCTION_MAP.md §11.21).
--
-- Website trung tâm không rao vé MoovPass nữa (PassTypePolicy.sellsOnWebsite). Mục "Học phí"
-- lấy thẳng từ Bảng giá học phí — một nguồn giá duy nhất — và chỉ hiện gói nào trung tâm bật
-- "Hiện trên website". Mặc định false: không gói nào tự lên web khi deploy.
--
-- Cột nằm trên từng version của gói (tuition_plans là lịch sử "đóng cũ + tạo mới"): sửa giá tạo
-- version mới thì service chép cờ sang; bật/tắt cờ sửa tại chỗ, không tạo version.

ALTER TABLE tuition_plans
    ADD COLUMN IF NOT EXISTS is_public boolean DEFAULT false NOT NULL;

COMMENT ON COLUMN tuition_plans.is_public IS
    'Hiện trên website công khai của trung tâm (mục Học phí). Chỉ có nghĩa với version đang áp dụng (effective_to IS NULL).';
