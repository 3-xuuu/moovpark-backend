CREATE TABLE ai_credit_alert_deliveries (
    id SERIAL PRIMARY KEY,
    root_partner_id INTEGER NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    period_start DATE NOT NULL,
    threshold_percent INTEGER NOT NULL CHECK (threshold_percent IN (80, 100)),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ai_credit_alert_period_threshold
        UNIQUE (root_partner_id, period_start, threshold_percent)
);

CREATE INDEX idx_ai_credit_alert_deliveries_period
    ON ai_credit_alert_deliveries(period_start);
