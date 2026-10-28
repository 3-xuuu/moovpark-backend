-- Read-only inventory for legacy revenue currency evidence. Compatible with V104 and later.
-- Run before V114 review. Results identify evidence gaps; they do not authorize a currency backfill.
-- Country, amount shape and current pricing are context only, never historical currency evidence.
BEGIN TRANSACTION READ ONLY;

-- Deployment state and whether unknown-currency rows were written before or after V104.
SELECT version, description, installed_on, success
  FROM flyway_schema_history
 ORDER BY installed_rank DESC
 LIMIT 5;

WITH cutoff AS (
    SELECT installed_on
      FROM flyway_schema_history
     WHERE version = '104'
)
SELECT CASE WHEN r.occurred_at < c.installed_on THEN 'BEFORE_V104' ELSE 'AFTER_V104' END AS period,
       COUNT(*) AS rows,
       COUNT(*) FILTER (WHERE r.currency_code IS NULL) AS currency_null,
       MIN(r.occurred_at) AS first_row,
       MAX(r.occurred_at) AS last_row
  FROM revenue_ledger r
 CROSS JOIN cutoff c
 GROUP BY 1
 ORDER BY 1;

-- Scope the review by root without treating country as evidence.
SELECT r.complex_id,
       p.name,
       p.country,
       COUNT(*) AS revenue_rows,
       COUNT(*) FILTER (WHERE r.currency_code IS NULL) AS currency_null,
       SUM(r.gross_amount) AS signed_gross,
       STRING_AGG(DISTINCT r.source_type, ',' ORDER BY r.source_type) AS source_types
  FROM revenue_ledger r
  JOIN partners p ON p.id = r.complex_id
 GROUP BY r.complex_id, p.name, p.country
 ORDER BY r.complex_id;

-- Sources deleted after revenue posting. These rows need document review, not an inferred replacement source.
SELECT r.id AS revenue_ledger_id,
       r.complex_id,
       r.source_type,
       r.source_ref_id,
       r.gross_amount,
       r.occurred_at
  FROM revenue_ledger r
 WHERE (r.source_type IN ('REGISTRATION_FEE', 'REGISTRATION_REVERSAL')
        AND NOT EXISTS (SELECT 1 FROM registration_requests x WHERE x.id = r.source_ref_id))
    OR (r.source_type IN ('MOOVPASS_STANDALONE', 'MOOVPASS_TOPUP')
        AND NOT EXISTS (SELECT 1 FROM moov_pass_keys x WHERE x.id = r.source_ref_id))
    OR (r.source_type = 'GUEST_ORDER'
        AND NOT EXISTS (SELECT 1 FROM guest_orders x WHERE x.id = r.source_ref_id))
    OR (r.source_type IN ('EVENT_TICKET', 'EVENT_TICKET_REVERSAL')
        AND NOT EXISTS (SELECT 1 FROM event_registrations x WHERE x.id = r.source_ref_id))
    OR (r.source_type IN ('POINT_TOPUP', 'POINT_TOPUP_VOID')
        AND NOT EXISTS (SELECT 1 FROM point_topups x WHERE x.id = r.source_ref_id))
 ORDER BY r.complex_id, r.id;

-- Legacy logical reversals may predate reverses_entry_id. Show the best source-ref candidate; do not auto-link it.
SELECT rev.id AS reversal_id,
       rev.complex_id,
       rev.source_type,
       rev.source_ref_id,
       rev.gross_amount AS reversal_amount,
       rev.reverses_entry_id,
       linked.id AS linked_original_id,
       candidate.id AS candidate_original_id,
       candidate.gross_amount AS candidate_original_amount,
       rev.note
  FROM revenue_ledger rev
  LEFT JOIN revenue_ledger linked ON linked.id = rev.reverses_entry_id
  LEFT JOIN LATERAL (
      SELECT original.id, original.gross_amount
        FROM revenue_ledger original
       WHERE original.complex_id = rev.complex_id
         AND original.source_ref_id = rev.source_ref_id
         AND original.source_type = CASE rev.source_type
             WHEN 'REGISTRATION_REVERSAL' THEN 'REGISTRATION_FEE'
             WHEN 'EVENT_TICKET_REVERSAL' THEN 'EVENT_TICKET'
             ELSE NULL
         END
         AND original.occurred_at <= rev.occurred_at
       ORDER BY original.occurred_at DESC, original.id DESC
       LIMIT 1
  ) candidate ON TRUE
 WHERE rev.source_type IN ('REGISTRATION_REVERSAL', 'EVENT_TICKET_REVERSAL')
   AND (rev.reverses_entry_id IS NULL OR linked.id IS NULL)
 ORDER BY rev.complex_id, rev.id;

-- Immutable source snapshots that can support individual rows.
SELECT r.id AS revenue_ledger_id,
       r.complex_id,
       r.source_ref_id AS guest_order_id,
       r.gross_amount,
       r.currency_code AS ledger_currency,
       g.total_amount AS source_amount,
       g.currency_code AS source_currency,
       g.status AS source_status
  FROM revenue_ledger r
  JOIN guest_orders g ON g.id = r.source_ref_id
 WHERE r.source_type = 'GUEST_ORDER'
 ORDER BY r.complex_id, r.id;

SELECT r.id AS revenue_ledger_id,
       r.complex_id,
       r.source_ref_id AS point_topup_id,
       r.gross_amount,
       r.currency_code AS ledger_currency,
       t.amount AS source_amount,
       t.currency_code AS source_currency,
       t.channel AS source_channel,
       t.status AS source_status
  FROM revenue_ledger r
  JOIN point_topups t ON t.id = r.source_ref_id
 WHERE r.source_type = 'POINT_TOPUP'
 ORDER BY r.complex_id, r.id;

SELECT r.id AS revenue_ledger_id,
       r.complex_id,
       r.source_ref_id AS moovpass_key_id,
       r.gross_amount,
       r.currency_code AS ledger_currency,
       t.id AS topup_request_id,
       t.total_amount AS source_amount,
       t.currency_code AS source_currency,
       t.status AS source_status
  FROM revenue_ledger r
  LEFT JOIN moov_pass_topup_requests t ON t.moov_pass_key_id = r.source_ref_id AND t.status = 'PAID'
 WHERE r.source_type = 'MOOVPASS_TOPUP'
 ORDER BY r.complex_id, r.id, t.id;

-- Registration invoices before V104 may exist without currency evidence. Count them; do not use amount or country instead.
SELECT r.id AS revenue_ledger_id,
       r.complex_id,
       r.source_ref_id AS registration_id,
       r.gross_amount,
       r.currency_code AS ledger_currency,
       COUNT(i.id) FILTER (WHERE i.status = 'CONFIRMED') AS confirmed_invoices,
       STRING_AGG(DISTINCT i.currency_code, ',') FILTER (WHERE i.currency_code IS NOT NULL) AS invoice_currencies
  FROM revenue_ledger r
  LEFT JOIN invoices i ON i.registration_request_id = r.source_ref_id
 WHERE r.source_type IN ('REGISTRATION_FEE', 'REGISTRATION_REVERSAL')
 GROUP BY r.id, r.complex_id, r.source_ref_id, r.gross_amount, r.currency_code
 ORDER BY r.complex_id, r.id;

-- Point-wallet consistency and CREDIT presence. No CREDIT rows means V96-V115 data paths remain unexercised.
SELECT w.id AS wallet_id,
       w.root_partner_id,
       w.paid_balance,
       w.bonus_balance,
       COALESCE(SUM(l.paid_delta), 0) AS paid_delta_sum,
       COALESCE(SUM(l.bonus_delta), 0) AS bonus_delta_sum,
       MAX(l.paid_after) FILTER (
           WHERE l.id = (SELECT MAX(x.id) FROM point_ledger x WHERE x.wallet_id = w.id)
       ) AS last_paid_after,
       MAX(l.bonus_after) FILTER (
           WHERE l.id = (SELECT MAX(x.id) FROM point_ledger x WHERE x.wallet_id = w.id)
       ) AS last_bonus_after
  FROM point_wallets w
  LEFT JOIN point_ledger l ON l.wallet_id = w.id
 GROUP BY w.id, w.root_partner_id, w.paid_balance, w.bonus_balance
 ORDER BY w.root_partner_id, w.id;

SELECT channel,
       status,
       COUNT(*) AS rows,
       COALESCE(SUM(amount), 0) AS amount
  FROM point_topups
 GROUP BY channel, status
 ORDER BY channel, status;

COMMIT;
