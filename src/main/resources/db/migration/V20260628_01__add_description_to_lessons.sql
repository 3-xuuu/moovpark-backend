-- Lesson thêm mô tả ngắn (free-text) hiển thị ở danh sách bài học + form.
-- Tách khỏi `content` (JSON Activities khớp schema mobile) để mô tả thuần text không phá parse.
ALTER TABLE lessons
    ADD COLUMN description TEXT;
