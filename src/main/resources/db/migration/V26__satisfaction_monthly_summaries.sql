CREATE TABLE satisfaction_monthly_summaries (
    id SERIAL PRIMARY KEY,
    root_tenant_id INTEGER NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    branch_id INTEGER REFERENCES partners(id) ON DELETE CASCADE,
    summary_month DATE NOT NULL,
    top_praises JSONB NOT NULL DEFAULT '[]'::jsonb,
    recurring_issues JSONB NOT NULL DEFAULT '[]'::jsonb,
    representative_source_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    model VARCHAR(120), prompt_tokens INTEGER, completion_tokens INTEGER,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uq_satisfaction_monthly_summary_scope
    ON satisfaction_monthly_summaries(root_tenant_id, COALESCE(branch_id, -1), summary_month);
ALTER TABLE satisfaction_monthly_summaries
    ADD CONSTRAINT ck_satisfaction_summary_month_start CHECK (EXTRACT(DAY FROM summary_month) = 1);

ALTER TABLE satisfaction_feedback_classifications ADD COLUMN target_type VARCHAR(16);
ALTER TABLE satisfaction_feedback_classifications ADD COLUMN target_id INTEGER;
UPDATE satisfaction_feedback_classifications s SET target_type = r.target_type, target_id = r.target_id
FROM reviews r WHERE s.source_type = 'REVIEW' AND s.source_id = r.id::text;
CREATE INDEX idx_satisfaction_classified_target
    ON satisfaction_feedback_classifications(root_tenant_id, target_type, target_id, feedback_at DESC)
    WHERE status = 'CLASSIFIED';
