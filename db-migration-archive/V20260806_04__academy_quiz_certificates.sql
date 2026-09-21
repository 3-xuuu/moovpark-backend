-- =============================================================================
-- MoovPark Academy — Quiz + Chứng chỉ hoàn thành
-- Target DB: PostgreSQL
--
-- WHY quiz gắn vào LESSON (1-1) chứ không gắn vào course/module?
--   Bài kiểm tra phải nằm đúng vị trí của nó trong mục lục và được tick hoàn
--   thành như mọi bài khác. Gắn vào course/module sẽ đẻ ra một loại "nội dung
--   thứ hai" nằm ngoài cây bài học, kéo theo thứ tự riêng, tiến độ riêng, và một
--   nhánh if trong mọi màn hình.
--
-- WHY lưu đáp án dạng JSON trong 1 cột thay vì bảng `options` riêng?
--   Lựa chọn không có vòng đời độc lập: không ai truy vấn "tất cả đáp án chứa
--   chữ X", không ai sửa 1 đáp án lẻ ngoài ngữ cảnh câu hỏi. Chúng luôn được đọc
--   và ghi cùng câu hỏi cha.
-- =============================================================================

CREATE TABLE IF NOT EXISTS academy_quizzes (
    id           SERIAL PRIMARY KEY,
    -- 1 bài học có tối đa 1 quiz.
    lesson_id    INTEGER NOT NULL UNIQUE REFERENCES academy_lessons(id) ON DELETE CASCADE,
    -- Điểm tối thiểu để đạt, tính theo %.
    pass_score   INTEGER NOT NULL DEFAULT 70,
    -- 0 = không giới hạn số lần làm.
    max_attempts INTEGER NOT NULL DEFAULT 0,
    created_at   TIMESTAMP,
    updated_at   TIMESTAMP
);

CREATE TABLE IF NOT EXISTS academy_quiz_questions (
    id            SERIAL PRIMARY KEY,
    quiz_id       INTEGER NOT NULL REFERENCES academy_quizzes(id) ON DELETE CASCADE,
    question      TEXT NOT NULL,
    question_i18n TEXT,
    -- JSON: [{"key":"A","text":"...","correct":true}, ...]
    -- Nhiều đáp án đúng ⇒ câu hỏi nhiều lựa chọn; FE suy ra từ số phần tử correct.
    options_json  TEXT NOT NULL,
    explanation   TEXT,
    explanation_i18n TEXT,
    sort_order    INTEGER NOT NULL DEFAULT 0,
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_academy_quiz_questions_quiz
    ON academy_quiz_questions(quiz_id, sort_order);

-- WHY giữ MỌI lượt làm thay vì chỉ lượt tốt nhất?
--   Số lần làm lại là tín hiệu nội dung khó hiểu chỗ nào. Ghi đè chỉ để tiết
--   kiệm vài dòng là vứt đi dữ liệu duy nhất nói lên chất lượng bài giảng.
CREATE TABLE IF NOT EXISTS academy_quiz_attempts (
    id            SERIAL PRIMARY KEY,
    enrollment_id INTEGER NOT NULL REFERENCES academy_enrollments(id) ON DELETE CASCADE,
    quiz_id       INTEGER NOT NULL REFERENCES academy_quizzes(id)     ON DELETE CASCADE,
    score         INTEGER NOT NULL DEFAULT 0,
    passed        BOOLEAN NOT NULL DEFAULT false,
    -- JSON: {"<questionId>": ["A","C"]} — giữ lại để người học xem lại bài làm.
    answers_json  TEXT,
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_academy_quiz_attempts
    ON academy_quiz_attempts(enrollment_id, quiz_id);

-- ───────────────────────── Chứng chỉ hoàn thành ─────────────────────────
-- WHY snapshot tên người học + tên khoá thay vì join sống?
--   Giống certificate_students: chứng chỉ là bằng chứng tại MỘT thời điểm. Người
--   dùng đổi tên hay khoá học được đổi tiêu đề về sau không được phép làm sai
--   chứng chỉ đã cấp.
CREATE TABLE IF NOT EXISTS academy_certificates (
    id             SERIAL PRIMARY KEY,
    -- 1 lượt ghi danh cấp đúng 1 chứng chỉ → học lại không đẻ thêm bản mới.
    enrollment_id  INTEGER NOT NULL UNIQUE REFERENCES academy_enrollments(id) ON DELETE CASCADE,
    user_id        INTEGER NOT NULL REFERENCES users(id)            ON DELETE CASCADE,
    course_id      INTEGER NOT NULL REFERENCES academy_courses(id)  ON DELETE CASCADE,
    -- Mã tra cứu in trên chứng chỉ.
    certificate_no VARCHAR(40) NOT NULL UNIQUE,
    recipient_name VARCHAR(255),
    course_title   VARCHAR(255),
    issued_at      TIMESTAMP,
    created_at     TIMESTAMP,
    updated_at     TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_academy_certificates_user
    ON academy_certificates(user_id);

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP TABLE IF EXISTS academy_certificates;
-- DROP TABLE IF EXISTS academy_quiz_attempts;
-- DROP TABLE IF EXISTS academy_quiz_questions;
-- DROP TABLE IF EXISTS academy_quizzes;
