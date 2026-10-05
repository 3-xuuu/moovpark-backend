CREATE TABLE satisfaction_feedback_classifications (
    id                  SERIAL PRIMARY KEY,
    root_tenant_id      INTEGER NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    branch_id           INTEGER REFERENCES partners(id) ON DELETE SET NULL,
    source_type         VARCHAR(24) NOT NULL,
    source_id           VARCHAR(120) NOT NULL,
    rating              INTEGER,
    feedback_at         TIMESTAMP NOT NULL,
    topics              JSONB NOT NULL DEFAULT '[]'::jsonb,
    sentiment           VARCHAR(16),
    summary             TEXT,
    status              VARCHAR(16) NOT NULL DEFAULT 'GENERATING',
    alerted_at          TIMESTAMP,
    model               VARCHAR(120),
    prompt_tokens       INTEGER,
    completion_tokens   INTEGER,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_satisfaction_source UNIQUE (source_type, source_id),
    CONSTRAINT ck_satisfaction_rating CHECK (rating IS NULL OR rating BETWEEN 1 AND 5)
);

CREATE INDEX idx_satisfaction_tenant_time
    ON satisfaction_feedback_classifications(root_tenant_id, feedback_at DESC);
CREATE INDEX idx_satisfaction_alert
    ON satisfaction_feedback_classifications(root_tenant_id, alerted_at)
    WHERE status = 'CLASSIFIED';
