-- V77 — Giáo viên môn chấm phần riêng trong học bạ kỳ (docs/HOC_BA_DIEN_TU_PLAN.md Q9, §15).
--
-- Một lớp nhiều môn, mỗi môn một giáo viên. Môn = mục cấp 1 của khung đánh giá đã chốt cho lớp trong kỳ (`item_code`).
-- Gán theo lớp + kỳ vì khung chốt theo lớp + kỳ; mục không gán thì thuộc giáo viên chủ nhiệm (`classes.teacher_id`).
CREATE TABLE class_period_graders (
    id                  SERIAL PRIMARY KEY,
    class_id            INTEGER      NOT NULL,
    period_id           INTEGER      NOT NULL,
    item_code           VARCHAR(64)  NOT NULL,
    teacher_id          INTEGER      NOT NULL REFERENCES teachers(id) ON DELETE CASCADE,
    assigned_by_user_id INTEGER,
    created_at          TIMESTAMP,
    updated_at          TIMESTAMP,
    CONSTRAINT uq_class_period_graders UNIQUE (class_id, period_id, item_code),
    CONSTRAINT fk_class_period_graders_cp FOREIGN KEY (class_id, period_id)
        REFERENCES class_periods (class_id, period_id) ON DELETE CASCADE
);
CREATE INDEX idx_class_period_graders_teacher ON class_period_graders(teacher_id);

-- Nhận xét theo môn ({mã mục: chữ}) và vết ai cập nhật phần nào ({mã mục: {teacherId, at}}).
ALTER TABLE period_reports ADD COLUMN subject_comments TEXT;
ALTER TABLE period_reports ADD COLUMN part_updates TEXT;
