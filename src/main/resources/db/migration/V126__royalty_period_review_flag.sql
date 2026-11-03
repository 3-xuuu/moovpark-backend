-- Audit 2026-11-02 closeout: persist the royalty currency-review flag so a period that was
-- recalculated with unproven sources keeps showing the warning after it is opened/closed.
ALTER TABLE royalty_periods ADD COLUMN review_required BOOLEAN NOT NULL DEFAULT FALSE;
