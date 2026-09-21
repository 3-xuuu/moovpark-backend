-- =============================================================================
-- MoovPark — Migration: Add branch_id (home center) to students
-- Target DB: PostgreSQL
--
-- Branch delegation (Phase 5): "mỗi học viên ở một center". Mỗi HS có 1 "center
-- nhà" (branch_id = zone sở hữu chính) để chi nhánh thấy HS của mình ngay cả khi
-- chưa đăng ký lớp. Vẫn "học nhiều trung tâm" qua StudentClass (enrollment) chéo zone.
--
-- Mô hình:
--   root_tenant_id = Complex/Center (pool chung — GIỮ NGUYÊN).
--   branch_id = NULL  -> HS cấp chuỗi (root tạo, chưa gán chi nhánh).
--   branch_id = zoneId -> HS "nhà" của chi nhánh đó.
--
-- Hiển thị zone: branch_id = zone (nhà) OR enrolled lớp của zone (khách).
-- WHY nullable + không backfill: HS cũ giữ NULL (root vẫn thấy đủ qua root_tenant_id).
-- =============================================================================

ALTER TABLE students ADD COLUMN IF NOT EXISTS branch_id INTEGER NULL;

CREATE INDEX IF NOT EXISTS idx_students_branch ON students(branch_id);

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP INDEX IF EXISTS idx_students_branch;
-- ALTER TABLE students DROP COLUMN branch_id;
