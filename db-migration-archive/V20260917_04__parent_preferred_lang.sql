-- Ngôn ngữ PH tự chọn ở family-web (đổi mỗi lần bấm chuyển ngôn ngữ). Dùng để
-- Moov AI viết nháp báo cáo (report-draft) đúng ngôn ngữ PH đọc, thay vì ngôn
-- ngữ giao diện của GV/admin đang bấm "AI gợi ý" (bug: GV Việt viết cho PH
-- nước ngoài vẫn ra tiếng Việt). NULL = chưa từng đổi → fallback sourceLang tenant.
ALTER TABLE parents
    ADD COLUMN IF NOT EXISTS preferred_lang varchar(8);
