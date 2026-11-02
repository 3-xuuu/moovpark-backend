-- KPI targets are per currency. NULL stays for legacy rows written before V122;
-- readers may apply a NULL target only as the explicit legacy fallback.
ALTER TABLE kpi_targets ADD COLUMN currency_code VARCHAR(3);

ALTER TABLE kpi_targets
    ADD CONSTRAINT kpi_targets_currency_code_check
    CHECK (currency_code IS NULL OR currency_code ~ '^[A-Z]{3}$');

CREATE INDEX idx_kpi_targets_currency_lookup
    ON kpi_targets (partner_id, period, metric, currency_code);
