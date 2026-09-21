-- =============================================================================
-- MoovPark — Migration: Training Onboarding Gate
-- Target DB: PostgreSQL
--
-- Mục tiêu: buộc CENTER (chủ trung tâm vừa đăng ký) phải ĐỌC các tài liệu đào
-- tạo vận hành BẮT BUỘC trước khi được dùng dashboard.
--
-- Mô hình:
--   attachments.mandatory  = SYSTEM_ADMIN đánh dấu file nào là "bắt buộc đọc".
--                            Chỉ có nghĩa với row attachable_type=TRAINING_MATERIAL;
--                            các loại attachment khác giữ false, không ảnh hưởng.
--   training_material_reads = bảng nối N-N (partner ↔ attachment) ghi lại từng
--                            file mà partner đã tick "đã đọc".
--
-- "Hoàn tất đào tạo" = số file mandatory (lọc theo ngôn ngữ partner + 'all') đã
-- tick == tổng số file mandatory tương ứng. Hết file bắt buộc -> coi như xong.
--
-- WHY bảng nối thay vì 1 cột boolean trên partners?
--   Danh sách file thay đổi theo thời gian (admin upload thêm). Quan hệ N-N
--   partner↔file là mô hình đúng để biết partner đã đọc CHÍNH XÁC file nào, và
--   tự nhận diện file mới phát sinh sau khi partner từng "hoàn tất".
-- =============================================================================

-- 1. Cờ "bắt buộc đọc" trên attachment (chỉ dùng cho TRAINING_MATERIAL).
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS mandatory BOOLEAN NOT NULL DEFAULT false;

-- 2. Bảng ghi nhận partner đã đọc file đào tạo nào.
--    created_at (audit BaseEntity) đóng vai trò "thời điểm đọc".
CREATE TABLE IF NOT EXISTS training_material_reads (
    id            SERIAL PRIMARY KEY,
    partner_id    INTEGER     NOT NULL REFERENCES partners(id)    ON DELETE CASCADE,
    attachment_id INTEGER     NOT NULL REFERENCES attachments(id) ON DELETE CASCADE,
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,
    -- Một partner chỉ "đã đọc" một file đúng 1 lần (idempotent tick).
    CONSTRAINT uq_training_read_partner_attachment UNIQUE (partner_id, attachment_id)
);

-- Index tra cứu nhanh "partner X đã đọc những file nào" (status check mỗi lần vào dashboard).
CREATE INDEX IF NOT EXISTS idx_training_reads_partner
    ON training_material_reads(partner_id);

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP INDEX IF EXISTS idx_training_reads_partner;
-- DROP TABLE IF EXISTS training_material_reads;
-- ALTER TABLE attachments DROP COLUMN IF EXISTS mandatory;
