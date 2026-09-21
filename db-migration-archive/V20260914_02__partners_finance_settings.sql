-- ============================================================================
-- V20260914_02: partners.finance_settings — cấu hình tài chính cấp ROOT
--   (docs/COLLECTION_HUB_PLAN.md đợt B). JSON {confirmRoles: ["RECEPTION","ACCOUNTANT"]}.
--
-- WHY JSON trên partners thay vì bảng permission mới?
--   Chỉ có 1 quyết định cần cấu hình (role staff nào được bấm "đã nhận tiền");
--   mirror delegated_capabilities. NULL = mặc định [RECEPTION, ACCOUNTANT] =
--   hành vi trước đợt B. Chỉ root (CENTER/COMPLEX) có giá trị; zone đọc theo root.
-- ============================================================================
ALTER TABLE partners
    ADD COLUMN IF NOT EXISTS finance_settings TEXT NULL;
