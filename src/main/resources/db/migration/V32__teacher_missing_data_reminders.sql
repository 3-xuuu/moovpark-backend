CREATE TABLE teacher_missing_data_reminders (
    id BIGSERIAL PRIMARY KEY,
    root_tenant_id INTEGER NOT NULL REFERENCES partners(id),
    teacher_id INTEGER NOT NULL REFERENCES teachers(id),
    week_start DATE NOT NULL,
    missing_count INTEGER NOT NULL CHECK (missing_count > 0),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_teacher_missing_data_reminder UNIQUE (root_tenant_id, teacher_id, week_start)
);

CREATE INDEX ix_teacher_missing_data_reminders_teacher
    ON teacher_missing_data_reminders(teacher_id, week_start DESC);
