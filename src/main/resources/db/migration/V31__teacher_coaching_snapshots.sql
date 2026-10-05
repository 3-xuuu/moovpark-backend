CREATE TABLE teacher_coaching_snapshots (
    id SERIAL PRIMARY KEY,
    root_tenant_id INTEGER NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    teacher_id INTEGER NOT NULL REFERENCES teachers(id) ON DELETE CASCADE,
    coaching_month DATE NOT NULL,
    metrics_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    evidence_snapshot JSONB NOT NULL DEFAULT '[]'::jsonb,
    strengths JSONB NOT NULL DEFAULT '[]'::jsonb,
    improvements JSONB NOT NULL DEFAULT '[]'::jsonb,
    tone_note TEXT,
    model VARCHAR(120),
    prompt_tokens INTEGER,
    completion_tokens INTEGER,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_teacher_coaching_month UNIQUE (root_tenant_id, teacher_id, coaching_month),
    CONSTRAINT ck_teacher_coaching_month_start CHECK (EXTRACT(DAY FROM coaching_month) = 1)
);
