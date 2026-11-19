-- TC-E-09: an explicit installment schedule (N periods with due dates) on top of the
-- existing allocation ledger. Allocations stay the money source of truth; periods only
-- define the expected dates/amounts.
CREATE TABLE IF NOT EXISTS tuition_installment_plans (
    id BIGSERIAL PRIMARY KEY,
    charge_id INTEGER NOT NULL UNIQUE REFERENCES tuition_charges(id),
    periods_count INTEGER NOT NULL CHECK (periods_count BETWEEN 1 AND 36),
    total_amount NUMERIC(18,2) NOT NULL,
    currency_code VARCHAR(3) NOT NULL,
    created_by INTEGER NOT NULL REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS tuition_installment_periods (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES tuition_installment_plans(id) ON DELETE CASCADE,
    seq INTEGER NOT NULL,
    due_date DATE NOT NULL,
    amount NUMERIC(18,2) NOT NULL CHECK (amount > 0),
    UNIQUE (plan_id, seq)
);
CREATE INDEX IF NOT EXISTS idx_installment_periods_plan ON tuition_installment_periods(plan_id, seq);
