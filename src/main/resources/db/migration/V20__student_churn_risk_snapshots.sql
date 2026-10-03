CREATE TABLE student_churn_risk_snapshots (
    id serial PRIMARY KEY,
    created_at timestamp(6) without time zone,
    updated_at timestamp(6) without time zone,
    root_tenant_id integer NOT NULL,
    branch_id integer,
    student_id integer NOT NULL,
    assessment_week date NOT NULL,
    assessed_at date NOT NULL,
    score integer NOT NULL,
    level varchar(10) NOT NULL,
    signals text DEFAULT '[]' NOT NULL,
    reason text,
    evidence_codes text DEFAULT '[]' NOT NULL,
    approach text DEFAULT '[]' NOT NULL,
    message_draft text,
    status varchar(16) DEFAULT 'GENERATING' NOT NULL,
    handling_note text,
    handled_by_user_id integer,
    handled_at timestamp(6) without time zone,
    contacted_at timestamp(6) without time zone,
    model varchar(120),
    prompt_tokens integer,
    completion_tokens integer,
    CONSTRAINT student_churn_risk_root_fk
        FOREIGN KEY (root_tenant_id) REFERENCES partners(id) ON DELETE CASCADE,
    CONSTRAINT student_churn_risk_branch_fk
        FOREIGN KEY (branch_id) REFERENCES partners(id) ON DELETE SET NULL,
    CONSTRAINT student_churn_risk_student_fk
        FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
    CONSTRAINT student_churn_risk_handled_by_fk
        FOREIGN KEY (handled_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT student_churn_risk_score_check CHECK (score BETWEEN 30 AND 100),
    CONSTRAINT student_churn_risk_level_check CHECK (level IN ('MEDIUM', 'HIGH')),
    CONSTRAINT student_churn_risk_status_check
        CHECK (status IN ('GENERATING', 'OPEN', 'CONTACTED', 'RESOLVED', 'DISMISSED')),
    CONSTRAINT student_churn_risk_token_check
        CHECK ((prompt_tokens IS NULL OR prompt_tokens >= 0)
           AND (completion_tokens IS NULL OR completion_tokens >= 0)),
    CONSTRAINT uq_student_churn_risk_week UNIQUE (root_tenant_id, student_id, assessment_week)
);

CREATE INDEX idx_student_churn_risk_root_status_week
    ON student_churn_risk_snapshots (root_tenant_id, status, assessment_week DESC);
CREATE INDEX idx_student_churn_risk_branch_status_week
    ON student_churn_risk_snapshots (branch_id, status, assessment_week DESC)
    WHERE branch_id IS NOT NULL;
CREATE INDEX idx_student_churn_risk_student_week
    ON student_churn_risk_snapshots (student_id, assessment_week DESC);

COMMENT ON TABLE student_churn_risk_snapshots IS
    'Weekly deterministic churn evidence with AI wording and internal handling state.';
