-- ════════════════════════════════════════════════════════════════════════
-- Thêm cột closed_at cho classes (đóng lớp).
--
-- WHY: Mô hình "học theo kỳ" = 1 lớp 1 lứa; hết kỳ thì ĐÓNG lớp, mở lớp mới
-- (không tái dùng lớp cho lứa mới). Lớp đã đóng phải ẩn khỏi dropdown đăng ký
-- để không nhận HS mới. Dùng timestamp (null = đang mở) thay vì boolean để giữ
-- audit "đóng lúc nào". Reopen = set null lại.
--
-- PostgreSQL syntax. Nullable (lớp hiện tại đều đang mở).
-- ════════════════════════════════════════════════════════════════════════

ALTER TABLE classes
    ADD COLUMN IF NOT EXISTS closed_at TIMESTAMP;
