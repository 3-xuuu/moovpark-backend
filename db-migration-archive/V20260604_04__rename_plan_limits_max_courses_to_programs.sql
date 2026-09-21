-- ============================================================================
-- V20260604_04: Doi quota tu COURSE sang PROGRAM trong plan_limits.
-- Target DB: PostgreSQL
--
-- WHY: Quota theo goi phai gioi han o cap PROGRAM (chuong trinh) — cap nhom cao
--   nhat — chu KHONG phai tung Course le. Truoc day cot max_courses + gate o
--   createCourse. Doi sang max_programs + gate o createProgram. Course tro thanh
--   unlimited (khong con bi dem). Gia tri so cua tung goi GIU NGUYEN (Trial=3,...)
--   — gio mang nghia "so chuong trinh toi da".
--
-- WHY rename (khong drop+add): bao toan gia tri da seed cho 4 goi. Rename cot la
--   thao tac metadata, khong dung cham du lieu.
-- WHY DO-block guard: RENAME COLUMN khong ho tro IF EXISTS — chi rename khi cot
--   cu con ton tai va cot moi chua co (idempotent, an toan re-run).
-- ============================================================================

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'plan_limits' AND column_name = 'max_courses'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'plan_limits' AND column_name = 'max_programs'
    ) THEN
        ALTER TABLE plan_limits RENAME COLUMN max_courses TO max_programs;
    END IF;
END $$;
