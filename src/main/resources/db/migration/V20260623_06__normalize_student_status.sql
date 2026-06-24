-- Chuẩn hoá status học viên về 4 canonical (đồng bộ FE↔BE):
--   Currently studying | Temporarily suspended | No longer studying | Finish
-- FE cũ từng gửi 'Dropped out' (không thuộc enum BE) → map về 'No longer studying'.
-- 'Temporarily suspended' giờ là status hợp lệ (Bảo lưu / Tạm nghỉ) → giữ nguyên.
UPDATE students SET status = 'No longer studying' WHERE status = 'Dropped out';
