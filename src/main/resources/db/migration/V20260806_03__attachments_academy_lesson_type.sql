-- =============================================================================
-- MoovPark Academy — thêm loại attachment ACADEMY_LESSON
-- Target DB: PostgreSQL
--
-- WHY KHÔNG dùng lại 'TRAINING_MATERIAL' cho file của bài học Academy?
--   V20260806_02 migrate dữ liệu bằng cách quét chính xác
--   `attachable_type = 'TRAINING_MATERIAL'`. Nếu file upload mới cho bài học cũng
--   mang type đó, mỗi lần migration được chạy lại (môi trường mới, restore DB) sẽ
--   biến chúng thành "tài liệu cũ" và đẻ thêm khoá/bài trùng. Một enum riêng cắt
--   đứt vòng lặp đó.
--
-- GOTCHA hệ thống: ddl-auto=update KHÔNG tự sửa CHECK constraint cũ → phải
-- DROP/ADD tường minh, đúng như V20260528_02 đã làm.
-- =============================================================================

ALTER TABLE attachments DROP CONSTRAINT IF EXISTS attachments_attachable_type_check;
ALTER TABLE attachments ADD CONSTRAINT attachments_attachable_type_check
    CHECK (attachable_type IN ('ASSIGNMENT', 'SUBMISSION', 'LESSON', 'ESTIMATE',
                               'TRAINING_MATERIAL', 'ACADEMY_LESSON'));

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- ALTER TABLE attachments DROP CONSTRAINT IF EXISTS attachments_attachable_type_check;
-- ALTER TABLE attachments ADD CONSTRAINT attachments_attachable_type_check
--     CHECK (attachable_type IN ('ASSIGNMENT','SUBMISSION','LESSON','ESTIMATE','TRAINING_MATERIAL'));
