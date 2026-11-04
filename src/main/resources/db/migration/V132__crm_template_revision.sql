-- CRM Phase 5: revision cho mẫu thư.
-- Chỉ thêm cột có default: app cũ vẫn đọc/ghi được, lần update đầu tiên của app mới sẽ tăng revision.
ALTER TABLE crm_templates
    ADD COLUMN revision INTEGER NOT NULL DEFAULT 0;

COMMENT ON COLUMN crm_templates.revision IS
    'Số revision tăng khi sửa; client gửi expectedRevision, lệch thì 409 CRM_TEMPLATE_CONFLICT';
