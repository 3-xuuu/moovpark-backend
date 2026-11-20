-- TC-E-12: cashier shift for tuition cash collection. Opening float, expected cash,
-- counted cash and a mandatory difference reason at close.
CREATE TABLE IF NOT EXISTS cashier_shifts (
    id BIGSERIAL PRIMARY KEY,
    partner_id INTEGER NOT NULL REFERENCES partners(id),
    opened_by_user_id INTEGER NOT NULL REFERENCES users(id),
    opened_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    opening_float NUMERIC(18,2) NOT NULL DEFAULT 0 CHECK (opening_float >= 0),
    closed_by_user_id INTEGER REFERENCES users(id),
    closed_at TIMESTAMP,
    counted_cash NUMERIC(18,2),
    expected_cash NUMERIC(18,2),
    difference NUMERIC(18,2),
    difference_reason TEXT,
    status VARCHAR(10) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'CLOSED')),
    currency_code VARCHAR(3) NOT NULL DEFAULT 'VND'
);
CREATE INDEX IF NOT EXISTS idx_cashier_shifts_open ON cashier_shifts(partner_id, status);
