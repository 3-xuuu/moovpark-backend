CREATE TABLE voice_note_drafts (
    id BIGSERIAL PRIMARY KEY,
    root_tenant_id INTEGER NOT NULL REFERENCES partners(id),
    teacher_id INTEGER NOT NULL REFERENCES teachers(id),
    class_schedule_id INTEGER NOT NULL REFERENCES class_schedules(id),
    transcript TEXT NOT NULL,
    notes_json JSONB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_voice_note_draft_session UNIQUE (root_tenant_id, teacher_id, class_schedule_id)
);
