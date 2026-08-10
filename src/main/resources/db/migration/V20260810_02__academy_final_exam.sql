-- =============================================================================
-- MoovPark Academy — bài thi cuối khoá (final exam)
--
-- WHY thêm course_id vào academy_quizzes thay vì bắt final exam làm 1 "bài học"
-- ẩn? Migration V20260806_04 cố tình thiết kế quiz 1-1 với LESSON để nằm đúng vị
-- trí trong mục lục. Final exam khác bản chất: nó KHÔNG thuộc chương nào, là điều
-- kiện cổng SAU KHI đã xong mọi bài học, trước khi cấp chứng chỉ — nhét vào cây
-- module/lesson sẽ phải bịa ra 1 module giả "Bài thi" chỉ để chứa nó. Thêm
-- course_id (loại trừ lẫn nhau với lesson_id qua CHECK) tách rõ 2 khái niệm mà
-- vẫn dùng chung bảng câu hỏi/lượt làm — logic chấm điểm không nhân đôi.
-- =============================================================================

ALTER TABLE academy_quizzes ALTER COLUMN lesson_id DROP NOT NULL;

ALTER TABLE academy_quizzes
    ADD COLUMN IF NOT EXISTS course_id INTEGER REFERENCES academy_courses(id) ON DELETE CASCADE;

-- 1 khoá tối đa 1 bài thi cuối khoá. UNIQUE cho phép nhiều NULL (mọi quiz gắn
-- lesson) — không xung đột với các quiz cấp bài học hiện có.
ALTER TABLE academy_quizzes ADD CONSTRAINT uq_academy_quiz_course UNIQUE (course_id);

ALTER TABLE academy_quizzes ADD CONSTRAINT chk_academy_quiz_owner
    CHECK ((lesson_id IS NOT NULL AND course_id IS NULL)
        OR (lesson_id IS NULL AND course_id IS NOT NULL));

-- Điểm bài thi cuối khoá tại thời điểm cấp — snapshot giống recipient_name/
-- course_title, không join sống sang academy_quiz_attempts.
ALTER TABLE academy_certificates ADD COLUMN IF NOT EXISTS final_score INTEGER;

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- ALTER TABLE academy_certificates DROP COLUMN IF EXISTS final_score;
-- ALTER TABLE academy_quizzes DROP CONSTRAINT IF EXISTS chk_academy_quiz_owner;
-- ALTER TABLE academy_quizzes DROP CONSTRAINT IF EXISTS uq_academy_quiz_course;
-- ALTER TABLE academy_quizzes DROP COLUMN IF EXISTS course_id;
-- ALTER TABLE academy_quizzes ALTER COLUMN lesson_id SET NOT NULL;
