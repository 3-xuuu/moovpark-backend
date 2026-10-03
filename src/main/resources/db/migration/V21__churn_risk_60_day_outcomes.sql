ALTER TABLE student_churn_risk_snapshots
    ADD COLUMN retained_after_60_days boolean,
    ADD COLUMN outcome_evaluated_at timestamp(6) without time zone;

CREATE INDEX idx_student_churn_risk_outcome_pending
    ON student_churn_risk_snapshots (assessed_at, id)
    WHERE retained_after_60_days IS NULL AND status <> 'GENERATING';

COMMENT ON COLUMN student_churn_risk_snapshots.retained_after_60_days IS
    'Frozen student retention outcome, evaluated on the first daily job at least 60 days after assessment.';
