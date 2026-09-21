-- ════════════════════════════════════════════════════════════════════════
-- Thêm cột number_of_sessions cho classes.
--
-- WHY: Số buổi của 1 lớp trước đây CHỈ suy ra từ số row class_schedules. Lớp
-- chưa lên lịch mà confirm đăng ký → MoovPass bundled rơi vào fallback đoán mò
-- (CenterKeyConfig.defaultSessions hoặc hằng số 10). Cho admin nhập số buổi
-- ngay khi tạo lớp → nguồn CHÍNH, chính xác theo gói khoá học đã bán, không phụ
-- thuộc việc đã tạo schedule hay chưa.
--
-- PostgreSQL syntax. Nullable (lớp cũ chưa có → fallback đếm schedule như cũ).
-- ════════════════════════════════════════════════════════════════════════

ALTER TABLE classes
    ADD COLUMN IF NOT EXISTS number_of_sessions INTEGER;
