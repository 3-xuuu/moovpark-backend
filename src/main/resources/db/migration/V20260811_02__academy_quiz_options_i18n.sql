-- =============================================================================
-- Academy — dịch nội dung ĐÁP ÁN của câu hỏi trắc nghiệm
-- Target DB: PostgreSQL
--
-- VẤN ĐỀ: câu hỏi (question_i18n) và giải thích (explanation_i18n) đã được Azure
-- dịch đủ 6 ngôn ngữ từ V20260806_04, nhưng nội dung các lựa chọn A/B/C/D nằm
-- trong `options_json` thì KHÔNG có đường dịch nào. Người học đổi sang tiếng Thái
-- thấy câu hỏi tiếng Thái, giải thích tiếng Thái, còn bốn đáp án vẫn tiếng Việt —
-- mà đáp án chính là thứ họ phải chọn để được chấm điểm.
--
-- WHY cột riêng thay vì nhét bản dịch vào chính `options_json`?
--   `options_json` mang cờ `correct` — dữ liệu CHẤM ĐIỂM. Trộn bản dịch vào đó
--   khiến mỗi lần Azure ghi bản dịch là một lần ghi đè lên cấu trúc đáp án đúng;
--   một lỗi serialize là sai kết quả chấm của mọi người học. Tách ra thì đường
--   dịch không bao giờ chạm vào dữ liệu chấm điểm.
--
-- WHY Map<compositeKey, Map<lang,text>> thay vì Map<lang, mảng text>?
--   compositeKey = "option.<key>" (option.A, option.B...). Bám đúng pattern
--   about_pages.blocks_i18n / franchise_pages.sections_i18n: mỗi sự kiện dịch chỉ
--   ghi MỘT khoá con, các khoá khác giữ nguyên. Lưu theo mảng vị trí sẽ vỡ ngay
--   khi người soạn chèn thêm hoặc xoá một lựa chọn giữa chừng — bản dịch lệch
--   sang đáp án khác mà không có gì báo.
-- =============================================================================

ALTER TABLE academy_quiz_questions
    ADD COLUMN IF NOT EXISTS options_i18n TEXT;

COMMENT ON COLUMN academy_quiz_questions.options_i18n IS
    'Bản dịch nội dung lựa chọn. JSON: {"option.A": {"en":"...","th":"..."}, ...}. '
    'Khoá đúng vẫn nằm ở options_json — cột này KHÔNG chứa cờ correct.';

-- ---------------------------------------------------------------------------
-- BACKFILL
-- ---------------------------------------------------------------------------
-- Không backfill ở đây: bản dịch phải đi qua Azure, không sinh được bằng SQL.
-- Câu hỏi đã tạo trước migration này sẽ có options_i18n = NULL và hiển thị
-- nguyên văn ngôn ngữ nguồn — đúng hành vi cũ, không vỡ gì. Mở lại bộ câu hỏi
-- trong /admin/academy và bấm Lưu là fan-out dịch chạy cho toàn bộ lựa chọn.

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- ALTER TABLE academy_quiz_questions DROP COLUMN IF EXISTS options_i18n;
