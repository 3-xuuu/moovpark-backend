-- AI Insights §4.3 / §6.2 mục 6: khảo sát ngắn cuối khóa gửi phụ huynh để bổ sung dữ liệu hài lòng
-- khi số review tự nguyện quá ít. Mỗi học viên một khảo sát cho mỗi lớp đã đóng.
CREATE TABLE course_end_surveys (
    id              SERIAL PRIMARY KEY,
    root_tenant_id  INTEGER NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    branch_id       INTEGER REFERENCES partners(id) ON DELETE SET NULL,
    class_id        INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    student_id      INTEGER NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    parent_id       INTEGER NOT NULL REFERENCES parents(id) ON DELETE CASCADE,
    status          VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    overall_rating  INTEGER,
    teacher_rating  INTEGER,
    continue_intent VARCHAR(8),
    comment         TEXT,
    sent_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at      TIMESTAMP NOT NULL,
    answered_at     TIMESTAMP,
    CONSTRAINT uq_course_end_survey UNIQUE (class_id, student_id),
    CONSTRAINT ck_course_end_survey_status CHECK (status IN ('PENDING', 'ANSWERED', 'EXPIRED')),
    CONSTRAINT ck_course_end_survey_overall CHECK (overall_rating IS NULL OR overall_rating BETWEEN 1 AND 5),
    CONSTRAINT ck_course_end_survey_teacher CHECK (teacher_rating IS NULL OR teacher_rating BETWEEN 1 AND 5),
    CONSTRAINT ck_course_end_survey_intent CHECK (continue_intent IS NULL OR continue_intent IN ('YES', 'MAYBE', 'NO')),
    CONSTRAINT ck_course_end_survey_answer CHECK (
        status <> 'ANSWERED' OR (overall_rating IS NOT NULL AND teacher_rating IS NOT NULL
                                 AND continue_intent IS NOT NULL AND answered_at IS NOT NULL))
);

CREATE INDEX idx_course_end_survey_parent ON course_end_surveys(parent_id, status);
CREATE INDEX idx_course_end_survey_answered ON course_end_surveys(root_tenant_id, answered_at) WHERE status = 'ANSWERED';
