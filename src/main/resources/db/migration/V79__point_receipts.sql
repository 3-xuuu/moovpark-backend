CREATE TABLE point_receipt_counters (
    root_partner_id INTEGER NOT NULL REFERENCES partners(id),
    series VARCHAR(1) NOT NULL CHECK (series IN ('S', 'T', 'G')),
    year INTEGER NOT NULL,
    next_value BIGINT NOT NULL,
    PRIMARY KEY (root_partner_id, series, year)
);

ALTER TABLE point_orders ADD COLUMN receipt_no VARCHAR(20);
CREATE UNIQUE INDEX ux_point_orders_root_receipt_no
    ON point_orders(root_partner_id, receipt_no) WHERE receipt_no IS NOT NULL;

ALTER TABLE point_topups ADD COLUMN receipt_no VARCHAR(20);
ALTER TABLE point_topups ADD COLUMN package_name_snapshot VARCHAR(160);
ALTER TABLE point_topups ADD COLUMN payment_method VARCHAR(20);
ALTER TABLE point_topups ADD COLUMN vat_rate_snapshot NUMERIC(5,2);
CREATE UNIQUE INDEX ux_point_topups_root_receipt_no
    ON point_topups(root_partner_id, receipt_no) WHERE receipt_no IS NOT NULL;

ALTER TABLE point_programs ADD COLUMN topup_vat_rate NUMERIC(5,2);

ALTER TABLE point_wallets ADD COLUMN lock_reason VARCHAR(300);
ALTER TABLE point_wallets ADD COLUMN locked_at TIMESTAMP;
ALTER TABLE point_wallets ADD COLUMN locked_by_user_id INTEGER REFERENCES users(id);

ALTER TABLE invoices ADD COLUMN vat_rate NUMERIC(5,2);
ALTER TABLE invoices ADD COLUMN vat_amount NUMERIC(18,2);
ALTER TABLE invoices ADD COLUMN invoice_requested_at TIMESTAMP;
ALTER TABLE invoices ADD COLUMN einvoice_number VARCHAR(100);
ALTER TABLE invoices ADD COLUMN einvoice_issued_at TIMESTAMP;

WITH ranked AS (
    SELECT id, root_partner_id,
           CASE WHEN point_type = 'REWARD' THEN 'G' ELSE 'S' END AS series,
           EXTRACT(YEAR FROM created_at)::INTEGER AS y,
           ROW_NUMBER() OVER (
               PARTITION BY root_partner_id,
                   CASE WHEN point_type = 'REWARD' THEN 'G' ELSE 'S' END,
                   EXTRACT(YEAR FROM created_at)
               ORDER BY created_at, id
           ) AS n
    FROM point_orders
)
UPDATE point_orders o
SET receipt_no = r.series || RIGHT(r.y::TEXT, 2) || '-' || LPAD(r.n::TEXT, 6, '0')
FROM ranked r WHERE r.id = o.id;

WITH ranked AS (
    SELECT id, root_partner_id, EXTRACT(YEAR FROM paid_at)::INTEGER AS y,
           ROW_NUMBER() OVER (
               PARTITION BY root_partner_id, EXTRACT(YEAR FROM paid_at)
               ORDER BY paid_at, id
           ) AS n
    FROM point_topups
    WHERE status IN ('PAID', 'VOIDED') AND channel <> 'CREDIT' AND paid_at IS NOT NULL
)
UPDATE point_topups t
SET receipt_no = 'T' || RIGHT(r.y::TEXT, 2) || '-' || LPAD(r.n::TEXT, 6, '0')
FROM ranked r WHERE r.id = t.id;

INSERT INTO point_receipt_counters(root_partner_id, series, year, next_value)
SELECT root_partner_id, SUBSTRING(receipt_no, 1, 1),
       2000 + SUBSTRING(receipt_no, 2, 2)::INTEGER, COUNT(*) + 1
FROM (
    SELECT root_partner_id, receipt_no FROM point_orders WHERE receipt_no IS NOT NULL
    UNION ALL
    SELECT root_partner_id, receipt_no FROM point_topups WHERE receipt_no IS NOT NULL
) numbered
GROUP BY root_partner_id, SUBSTRING(receipt_no, 1, 1), SUBSTRING(receipt_no, 2, 2)
ON CONFLICT (root_partner_id, series, year)
DO UPDATE SET next_value = GREATEST(point_receipt_counters.next_value, EXCLUDED.next_value);
