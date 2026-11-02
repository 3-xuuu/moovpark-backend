CREATE TEMP TABLE revenue_ledger (
    id SERIAL PRIMARY KEY, complex_id INTEGER, zone_id INTEGER,
    occurred_at TIMESTAMP, currency_code VARCHAR(3), gross_amount NUMERIC(18,2)
) ON COMMIT DROP;

INSERT INTO revenue_ledger(complex_id, zone_id, occurred_at, currency_code, gross_amount) VALUES
    (1, 2, '2026-09-01 00:00:00', 'USD', 100),
    (1, 2, '2026-09-30 23:59:59.999999', 'USD', -40),
    (1, 3, '2026-09-10 12:00:00', 'VND', 0),
    (1, 4, '2026-09-10 12:00:00', NULL, 0),
    (1, 5, '2026-09-01 00:00:00', 'USD', 100),
    (1, 5, '2026-09-30 23:59:59.999999', 'USD', -100),
    (1, 5, '2026-09-10 12:00:00', 'VND', 0),
    (1, NULL, '2026-09-10 12:00:00', 'SGD', 20),
    (1, NULL, '2026-09-10 12:00:00', NULL, 0),
    (1, 2, '2026-10-01 00:00:00', 'EUR', 999),
    (1, 2, '2026-08-31 23:59:59.999999', 'GBP', 999),
    (9, 2, '2026-09-10 12:00:00', 'AUD', 999);
